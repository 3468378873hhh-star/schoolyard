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
 *
 * <p>v2.6.0 追加唯一约束保障：点赞/收藏/关注/标签关联表在 schema.sql 新建时
 * 已带唯一键，但老库若表先于唯一键存在（CREATE TABLE IF NOT EXISTS 不会补），
 * 重复点赞就可能落重复行。故启动时逐表检查「是否存在覆盖目标列的唯一索引」，
 * 不存在则先去重（同组保留最小 id）再建唯一索引；全程幂等，失败只记日志。
 */
@Component
public class IndexInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(IndexInitializer.class);

    private record IndexDef(String name, String table, String columns) {
    }

    /** 唯一约束定义：columns 为有序列名列表（去重与判重都按此列组） */
    private record UniqueDef(String name, String table, List<String> columns) {
    }

    private static final List<UniqueDef> UNIQUES = List.of(
            new UniqueDef("uk_user_article_like", "article_likes", List.of("user_id", "article_id")),
            new UniqueDef("uk_user_article_favorite", "article_favorites", List.of("user_id", "article_id")),
            new UniqueDef("uk_user_video_like", "video_likes", List.of("user_id", "video_id")),
            new UniqueDef("uk_user_video_favorite", "video_favorites", List.of("user_id", "video_id")),
            new UniqueDef("uk_user_follow", "follows", List.of("user_id", "follow_id")),
            new UniqueDef("uk_article_tag", "article_tags", List.of("article_id", "tag_id")),
            new UniqueDef("uk_video_tag", "video_tags", List.of("video_id", "tag_id")),
            // v2.7.0 评论点赞幂等：一人对一条评论至多一行
            new UniqueDef("uk_user_comment_like", "comment_likes", List.of("user_id", "comment_id"))
    );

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
    private final SchemaMigrator schemaMigrator;

    public IndexInitializer(JdbcTemplate jdbcTemplate, DataSource dataSource,
                            SchemaMigrator schemaMigrator) {
        this.jdbcTemplate = jdbcTemplate;
        this.dataSource = dataSource;
        this.schemaMigrator = schemaMigrator;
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
        // v2.7.0 结构迁移先行（建 comment_likes/补列），再补唯一约束
        schemaMigrator.ensureCommentExtras();
        schemaMigrator.ensureNotificationExtras();
        schemaMigrator.ensureVideoCover();
        ensureUniqueConstraints(product);
    }

    /** 幂等补齐点赞/收藏/关注等关系表的唯一约束（v2.6.0） */
    private void ensureUniqueConstraints(String product) {
        int created = 0;
        int existed = 0;
        int failed = 0;
        for (UniqueDef def : UNIQUES) {
            try {
                if (uniqueIndexExists(product, def)) {
                    existed++;
                    continue;
                }
                int removed = deduplicate(product, def);
                if (removed > 0) {
                    log.warn("IndexInitializer 建唯一索引 {} 前去重 {} 行（{}）",
                            def.name(), removed, def.table());
                }
                jdbcTemplate.execute("CREATE UNIQUE INDEX " + def.name()
                        + " ON " + def.table() + " (" + String.join(", ", def.columns()) + ")");
                created++;
                log.info("IndexInitializer 已创建唯一索引 {} ON {} ({})",
                        def.name(), def.table(), String.join(", ", def.columns()));
            } catch (Exception e) {
                if (isAlreadyExists(e)) {
                    existed++;
                } else {
                    failed++;
                    log.warn("IndexInitializer 创建唯一索引 {} 失败（不影响启动）: {}",
                            def.name(), e.toString());
                }
            }
        }
        log.info("IndexInitializer 唯一约束完成：新建 {}，已存在 {}，失败 {}（共 {}）",
                created, existed, failed, UNIQUES.size());
    }

    /** 是否已有覆盖目标列组（同序）的唯一索引，名字不同也算已有，避免重复建 */
    private boolean uniqueIndexExists(String product, UniqueDef def) {
        if (product.contains("mysql") || product.contains("mariadb")) {
            // 按索引聚合列序，与目标列组逐字比较（non_unique=0 即唯一索引）
            List<String> indexColumns = jdbcTemplate.queryForList(
                    "SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index) "
                            + "FROM information_schema.statistics "
                            + "WHERE table_schema = DATABASE() AND table_name = ? AND non_unique = 0 "
                            + "GROUP BY index_name",
                    String.class, def.table());
            String target = String.join(",", def.columns());
            return indexColumns.stream().anyMatch(target::equalsIgnoreCase);
        }
        // H2/未知方言：按索引名判断（冒烟测试够用）
        return indexExists(product, new IndexDef(def.name(), def.table(),
                String.join(", ", def.columns())));
    }

    /** 去重：同列组只保留最小 id 的一行，返回删除行数 */
    private int deduplicate(String product, UniqueDef def) {
        String cols = String.join(", ", def.columns());
        if (product.contains("mysql") || product.contains("mariadb")) {
            String joinOn = def.columns().stream()
                    .map(c -> "dup." + c + " = keep." + c)
                    .collect(java.util.stream.Collectors.joining(" AND "));
            return jdbcTemplate.update(
                    "DELETE dup FROM " + def.table() + " dup "
                            + "JOIN " + def.table() + " keep ON " + joinOn
                            + " AND dup.id > keep.id");
        }
        // H2 通用写法：删除 id 不在每组最小 id 集合中的行
        return jdbcTemplate.update(
                "DELETE FROM " + def.table() + " WHERE id NOT IN "
                        + "(SELECT MIN(id) FROM " + def.table() + " GROUP BY " + cols + ")");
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
