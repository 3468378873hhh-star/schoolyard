package com.example.campusblog.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * 用户行为事件记录（v2.0.0）：点赞/收藏/评论/搜索/关注时顺手记录，
 * 供后续推荐与统计使用。失败不影响主流程。
 */
@Service
public class BehaviorService {

    private final JdbcTemplate jdbcTemplate;

    public BehaviorService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void record(Long userId, String eventType, String targetType, Long targetId) {
        record(userId, eventType, targetType, targetId, null);
    }

    public void record(Long userId, String eventType, String targetType, Long targetId, String keyword) {
        try {
            jdbcTemplate.update(
                    "INSERT INTO behavior_events (user_id, event_type, target_type, target_id, keyword) VALUES (?, ?, ?, ?, ?)",
                    userId, eventType, targetType, targetId,
                    keyword == null ? null : (keyword.length() > 200 ? keyword.substring(0, 200) : keyword));
        } catch (Exception ignored) {
            // 行为记录是旁路功能，失败不影响主流程
        }
    }
}
