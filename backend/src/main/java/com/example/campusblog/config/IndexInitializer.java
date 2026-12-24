package com.example.campusblog.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.List;
import java.util.Locale;

/**
 * 数据库索引初始化（v2.2.0）：启动时幂等补建常用查询索引。
 *
 * <p>为什么不用 schema.sql 写 CREATE INDEX：MySQL 8 不支持 CREATE INDEX IF NOT EXISTS，
 * 而 schema.sql 每次启动都重跑（spring.sql.init.mode=always），裸 CREATE INDEX 第二次启动必报错；
 * 用存储过程 + DELIMITER 又与 Spring ScriptUtils 的分隔符处理不兼容。故选 Java 方案：
 * 先查 information_schema 判断索引是否存在，不存在才建，失败只记日志不阻断启动。
 *
 * <p>方言处理：MySQL 查 information_schema.statistics（table_schema = DATABASE()）；
 * H2 查 INFORMATION_SCHEMA.INDEXES（冒烟测试用）；其它/未知方言直接尝试建索引并吞掉
 * 「已存在」类错误。表不存在等异常同样只记 warn——索引是性能优化，不应让应用起不来。
 *
 * <p>索引清单（与 schema.sql 末尾注释保持一致）：
 * articles(status,created_at) 列表/热门、articles(author_id) 作者频道、
 * articles(category_id,status) 分类筛选、videos 同理三条、
 * comments(article_id,parent_id) / video_comments(video_id,parent_id) 评论树、
 * notifications(user_id,is_read,created_at) 未读通知、
 * behavior_events(user_id,event_type,created_at) 推荐画像、
 * search_logs(keyword,created_at) 热门搜索聚合、
 * article_tags(tag_id) / video_tags(tag_id) 标签反查（唯一键是 (x_id,tag_id) 帮不上 tag_id 前缀查询）、
 * follows(follow_id) 粉丝列表（唯一键是 (user_id,follow_id)，follow_id 非前缀）。
 */
@Component
public class IndexInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(IndexInitializer.class);

    private record IndexDef(String name, String table, String columns) {
    }

    private static final List<IndexDef> INDEXES = List.of(
            new IndexDef("idx_articles_status_created", "articles", "status, created_at"),
            new IndexDef("idx_articles_author", "articles", "author_id"),
            new IndexDef("idx_articles_category_status", "articles", "category_id, status"),
            new IndexDef("idx_videos_status_created", "videos", "status, created_at"),
            new IndexDef("idx_videos_author", "videos", "author_id"),
            new IndexDef("idx_videos_category_status", "videos", "category_id, status"),
            new IndexDef("idx_comments_article_parent", "comments", "article_id, parent_id"),
            new IndexDef("idx_video_comments_video_parent", "video_comments", "video_id, parent_id"),
            new IndexDef("idx_notifications_user_read_created", "notifications", "user_id, is_read, created_at"),
            new IndexDef("idx_behavior_user_type_created", "behavior_events", "user_id, event_type, created_at"),
            new IndexDef("idx_search_logs_keyword_created", "search_logs", "keyword, created_at"),
            new IndexDef("idx_article_tags_tag", "article_tags", "tag_id"),
            new IndexDef("idx_video_tags_tag", "video_tags", "tag_id"),
            new IndexDef("idx_follows_follow", "follows", "follow_id")
    );

    private final JdbcTemplate jdbcTemplate;
    private final DataSource dataSource;

    public IndexInitializer(JdbcTemplate jdbcTemplate, DataSource dataSource) {
        this.jdbcTemplate = jdbcTemplate;
        this.dataSource = dataSource;
    }

    @Override
    public void run(ApplicationArguments args) {
        String product = databaseProduct();
        int created = 0;
        int existed = 0;
        int failed = 0;
        for (IndexDef def : INDEXES) {
            try {
                if (indexExists(product, def)) {
                    existed++;
                    continue;
                }
                jdbcTemplate.execute("CREATE INDEX " + def.name()
                        + " ON " + def.table() + " (" + def.columns() + ")");
                created++;
                log.info("IndexInitializer 已创建索引 {} ON {} ({})", def.name(), def.table(), def.columns());
            } catch (Exception e) {
                if (isAlreadyExists(e)) {
                    existed++;
                } else {
                    // 表未建/权限不足等：只记日志，绝不阻断启动
                    failed++;
                    log.warn("IndexInitializer 创建索引 {} 失败（不影响启动）: {}", def.name(), e.toString());
                }
            }
        }
        log.info("IndexInitializer 完成：新建 {}，已存在 {}，失败 {}（共 {}）",
                created, existed, failed, INDEXES.size());
    }

    private String databaseProduct() {
        try (Connection conn = dataSource.getConnection()) {
            String name = conn.getMetaData().getDatabaseProductName();
            return name == null ? "" : name.toLowerCase(Locale.ROOT);
        } catch (Exception e) {
            log.warn("IndexInitializer 读取数据库类型失败，按未知方言处理: {}", e.toString());
            return "";
        }
    }

    private boolean indexExists(String product, IndexDef def) {
        if (product.contains("mysql") || product.contains("mariadb")) {
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM information_schema.statistics "
                            + "WHERE table_schema = DATABASE() AND table_name = ? AND index_name = ?",
                    Integer.class, def.table(), def.name());
            return count != null && count > 0;
        }
        if (product.contains("h2")) {
            // H2 标识符大小写取决于 DATABASE_TO_LOWER 等设置，统一大写比较
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM INFORMATION_SCHEMA.INDEXES WHERE UPPER(INDEX_NAME) = ?",
                    Integer.class, def.name().toUpperCase(Locale.ROOT));
            return count != null && count > 0;
        }
        // 未知方言：不预查，靠 CREATE INDEX 报错兜底判重
        return false;
    }

    private boolean isAlreadyExists(Exception e) {
        // 异常信息可能在 cause 链深处（Spring 把驱动异常包成 BadSqlGrammarException 等）
        for (Throwable t = e; t != null; t = t.getCause()) {
            String msg = String.valueOf(t.getMessage()).toLowerCase(Locale.ROOT);
            // MySQL 1061 Duplicate key name / H2 "already exists"
            if (msg.contains("duplicate key name") || msg.contains("already exists")) {
                return true;
            }
        }
        return false;
    }
}
