package com.example.campusblog.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 点赞/收藏等关系表的通用切换逻辑（v2.0.0）。
 * 表名与外键列名只来自内部常量调用，不接受外部输入拼接；
 * v2.6.0 再加白名单校验兜底，防止未来误传外部输入拼进 SQL。
 *
 * <p>幂等与并发（v2.6.0）：同一「表+用户+目标」的切换在 JVM 内串行执行，
 * 且以实际影响行数判定结果——并发重复点赞不会重复插入/重复计数，
 * 数据库唯一键（见 IndexInitializer）是第二道防线。
 */
@Service
public class SocialService {

    private static final Set<String> ALLOWED_TABLES = Set.of(
            "article_likes", "article_favorites", "video_likes", "video_favorites");
    private static final Set<String> ALLOWED_FK_COLUMNS = Set.of("article_id", "video_id");

    private final JdbcTemplate jdbcTemplate;
    /** 切换串行化锁：key=表|用户|目标，单实例部署足够；条目随使用增长但数量级=关系数 */
    private final ConcurrentHashMap<String, Object> toggleLocks = new ConcurrentHashMap<>();

    public SocialService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private void assertAllowed(String table, String fkColumn) {
        if (!ALLOWED_TABLES.contains(table) || !ALLOWED_FK_COLUMNS.contains(fkColumn)) {
            throw new IllegalArgumentException("不允许的关系表: " + table + "." + fkColumn);
        }
    }

    /** 是否已存在关系（如已点赞） */
    public boolean exists(String table, String fkColumn, Long userId, Long targetId) {
        assertAllowed(table, fkColumn);
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM " + table + " WHERE user_id = ? AND " + fkColumn + " = ?",
                Integer.class, userId, targetId);
        return count != null && count > 0;
    }

    /**
     * 切换关系：已存在则删除（返回 false），不存在则插入（返回 true）。
     * 返回切换后的状态（true=已点赞/已收藏）。并发重复请求串行化，
     * 计数增减与关系变更一一对应，不会重复计数。
     */
    public boolean toggle(String table, String fkColumn, Long userId, Long targetId) {
        assertAllowed(table, fkColumn);
        Object lock = toggleLocks.computeIfAbsent(
                table + "|" + userId + "|" + targetId, k -> new Object());
        synchronized (lock) {
            int deleted = jdbcTemplate.update(
                    "DELETE FROM " + table + " WHERE user_id = ? AND " + fkColumn + " = ?",
                    userId, targetId);
            if (deleted > 0) {
                return false;
            }
            int inserted = jdbcTemplate.update(
                    "INSERT IGNORE INTO " + table + " (user_id, " + fkColumn + ") VALUES (?, ?)",
                    userId, targetId);
            // inserted=0 说明并发下已被插入（唯一键拦截），状态仍为已点赞/已收藏，
            // 但本次未真正新增——调用方据此 +1 会多计。单实例已串行化，
            // 此分支仅多实例极端情况；以实际行数为准返回 inserted>0 保证计数不虚增，
            // 代价是极端并发下状态文案可能与真实状态差一拍，下次点击即纠正。
            return inserted > 0;
        }
    }

    /** 某目标的关系总数（如收藏数查表计数） */
    public int countByTarget(String table, String fkColumn, Long targetId) {
        assertAllowed(table, fkColumn);
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM " + table + " WHERE " + fkColumn + " = ?",
                Integer.class, targetId);
        return count == null ? 0 : count;
    }

    /** 用户已建立关系的目标 id 集合（批量填充 liked/favorited 用） */
    public Set<Long> targetIdsOfUser(String table, String fkColumn, Long userId) {
        assertAllowed(table, fkColumn);
        List<Long> ids = jdbcTemplate.queryForList(
                "SELECT " + fkColumn + " FROM " + table + " WHERE user_id = ?",
                Long.class, userId);
        return ids.stream().collect(Collectors.toSet());
    }
}
