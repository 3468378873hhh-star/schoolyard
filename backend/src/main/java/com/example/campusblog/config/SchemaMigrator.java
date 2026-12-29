package com.example.campusblog.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * v2.7.0 幂等结构迁移：评论点赞表 / 评论置顶列 / 通知评论锚点列。
 *
 * <p>新库由 schema.sql 直接建好；老库（线上 TiDB）表已存在，
 * CREATE TABLE IF NOT EXISTS 不会补列，故启动时（IndexInitializer 调用）
 * 与首次使用时（各接口调用 ensure*）双路幂等补齐，失败只记日志不阻断启动。
 * 相关实体字段标 @TableField(exist=false)，由 JdbcTemplate 原生 SQL 读写，
 * 迁移完成前 MyBatis 查询不会因缺列报错。
 */
@Component
public class SchemaMigrator {

    private static final Logger log = LoggerFactory.getLogger(SchemaMigrator.class);

    private final JdbcTemplate jdbcTemplate;
    private final DataSource dataSource;
    private final AtomicBoolean commentExtrasDone = new AtomicBoolean(false);
    private final AtomicBoolean notificationExtrasDone = new AtomicBoolean(false);
    private final AtomicBoolean videoCoverDone = new AtomicBoolean(false);

    public SchemaMigrator(JdbcTemplate jdbcTemplate, DataSource dataSource) {
        this.jdbcTemplate = jdbcTemplate;
        this.dataSource = dataSource;
    }

    /** comment_likes 表 + comments.pinned 列（评论点赞/置顶，v2.7.0） */
    public void ensureCommentExtras() {
        if (commentExtrasDone.get()) {
            return;
        }
        synchronized (commentExtrasDone) {
            if (commentExtrasDone.get()) {
                return;
            }
            try {
                jdbcTemplate.execute("CREATE TABLE IF NOT EXISTS comment_likes ("
                        + "id BIGINT AUTO_INCREMENT PRIMARY KEY, "
                        + "user_id BIGINT NOT NULL, "
                        + "comment_id BIGINT NOT NULL, "
                        + "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)");
                ensureColumn("comments", "pinned", "INT DEFAULT 0");
                commentExtrasDone.set(true);
            } catch (Exception e) {
                log.warn("SchemaMigrator 评论扩展迁移失败（稍后重试）: {}", e.toString());
            }
        }
    }

    /** notifications.comment_id 列（通知点击直达评论锚点，v2.7.0） */
    public void ensureNotificationExtras() {
        if (notificationExtrasDone.get()) {
            return;
        }
        synchronized (notificationExtrasDone) {
            if (notificationExtrasDone.get()) {
                return;
            }
            try {
                ensureColumn("notifications", "comment_id", "BIGINT");
                notificationExtrasDone.set(true);
            } catch (Exception e) {
                log.warn("SchemaMigrator 通知扩展迁移失败（稍后重试）: {}", e.toString());
            }
        }
    }

    /** videos.cover_image 列 + 自托管种子视频封面回填（v3.0.1，幂等） */
    public void ensureVideoCover() {
        if (videoCoverDone.get()) {
            return;
        }
        synchronized (videoCoverDone) {
            if (videoCoverDone.get()) {
                return;
            }
            try {
                ensureColumn("videos", "cover_image", "VARCHAR(500)");
                String[][] covers = {
                        {"/videos/cat-playing.mp4", "/covers/videos/cat-playing.jpg"},
                        {"/videos/campus-students.mp4", "/covers/videos/campus-students.jpg"},
                        {"/videos/skateboard-trick.mp4", "/covers/videos/skateboard-trick.jpg"},
                        {"/videos/latte-art.mp4", "/covers/videos/latte-art.jpg"},
                        {"/videos/gray-cat.mp4", "/covers/videos/gray-cat.jpg"},
                        {"/videos/skateboard.mp4", "/covers/videos/skateboard.jpg"},
                        {"/videos/city-timelapse.mp4", "/covers/videos/city-timelapse.jpg"},
                        {"/videos/dogs-playing.mp4", "/covers/videos/dogs-playing.jpg"},
                        {"/videos/night-basketball.mp4", "/covers/videos/night-basketball.jpg"},
                        {"/videos/making-coffee.mp4", "/covers/videos/making-coffee.jpg"},
                        {"/videos/beach-waves.mp4", "/covers/videos/beach-waves.jpg"},
                        {"/videos/animals-playing.mp4", "/covers/videos/animals-playing.jpg"}};
                for (String[] c : covers) {
                    jdbcTemplate.update("UPDATE videos SET cover_image = ? WHERE url = ?", c[1], c[0]);
                }
                videoCoverDone.set(true);
            } catch (Exception e) {
                log.warn("SchemaMigrator 视频封面迁移失败（稍后重试）: {}", e.toString());
            }
        }
    }

    private void ensureColumn(String table, String column, String definition) {
        if (columnExists(table, column)) {
            return;
        }
        jdbcTemplate.execute("ALTER TABLE " + table + " ADD COLUMN " + column + " " + definition);
        log.info("SchemaMigrator 已为 {} 添加列 {}", table, column);
    }

    private boolean columnExists(String table, String column) {
        String product = databaseProduct();
        try {
            if (product.contains("mysql") || product.contains("mariadb")) {
                Integer count = jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM information_schema.columns "
                                + "WHERE table_schema = DATABASE() AND table_name = ? AND column_name = ?",
                        Integer.class, table, column);
                return count != null && count > 0;
            }
            if (product.contains("h2")) {
                Integer count = jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS "
                                + "WHERE UPPER(TABLE_NAME) = ? AND UPPER(COLUMN_NAME) = ?",
                        Integer.class, table.toUpperCase(Locale.ROOT),
                        column.toUpperCase(Locale.ROOT));
                return count != null && count > 0;
            }
        } catch (Exception ignored) {
            // 查不到就尝试 ADD COLUMN，靠异常兜底
        }
        return false;
    }

    private String databaseProduct() {
        try (Connection conn = dataSource.getConnection()) {
            String name = conn.getMetaData().getDatabaseProductName();
            return name == null ? "" : name.toLowerCase(Locale.ROOT);
        } catch (Exception e) {
            return "";
        }
    }
}
