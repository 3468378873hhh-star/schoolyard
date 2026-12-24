package com.example.campusblog.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 点赞/收藏等关系表的通用切换逻辑（v2.0.0）。
 * 表名与外键列名只来自内部常量调用，不接受外部输入拼接。
 */
@Service
public class SocialService {

    private final JdbcTemplate jdbcTemplate;

    public SocialService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /** 是否已存在关系（如已点赞） */
    public boolean exists(String table, String fkColumn, Long userId, Long targetId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM " + table + " WHERE user_id = ? AND " + fkColumn + " = ?",
                Integer.class, userId, targetId);
        return count != null && count > 0;
    }

    /**
     * 切换关系：已存在则删除（返回 false），不存在则插入（返回 true）。
     * 返回切换后的状态（true=已点赞/已收藏）。
     */
    public boolean toggle(String table, String fkColumn, Long userId, Long targetId) {
        if (exists(table, fkColumn, userId, targetId)) {
            jdbcTemplate.update(
                    "DELETE FROM " + table + " WHERE user_id = ? AND " + fkColumn + " = ?",
                    userId, targetId);
            return false;
        }
        jdbcTemplate.update(
                "INSERT IGNORE INTO " + table + " (user_id, " + fkColumn + ") VALUES (?, ?)",
                userId, targetId);
        return true;
    }

    /** 某目标的关系总数（如收藏数查表计数） */
    public int countByTarget(String table, String fkColumn, Long targetId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM " + table + " WHERE " + fkColumn + " = ?",
                Integer.class, targetId);
        return count == null ? 0 : count;
    }

    /** 用户已建立关系的目标 id 集合（批量填充 liked/favorited 用） */
    public Set<Long> targetIdsOfUser(String table, String fkColumn, Long userId) {
        List<Long> ids = jdbcTemplate.queryForList(
                "SELECT " + fkColumn + " FROM " + table + " WHERE user_id = ?",
                Long.class, userId);
        return ids.stream().collect(Collectors.toSet());
    }
}
