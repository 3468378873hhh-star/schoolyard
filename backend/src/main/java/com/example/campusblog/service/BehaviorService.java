package com.example.campusblog.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 用户行为事件记录（v2.0.0）：点赞/收藏/评论/搜索/关注时顺手记录，
 * 供后续推荐与统计使用。失败不影响主流程。
 *
 * <p>v3.1.0 性能：改为单线程异步写入。此前同步 INSERT 占一次远程 DB 往返
 * （约 0.3s），拖慢文章详情/搜索等主接口；行为数据允许少量丢失。
 */
@Service
public class BehaviorService {

    private final JdbcTemplate jdbcTemplate;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "behavior-writer");
        t.setDaemon(true);
        return t;
    });

    public BehaviorService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void record(Long userId, String eventType, String targetType, Long targetId) {
        record(userId, eventType, targetType, targetId, null);
    }

    public void record(Long userId, String eventType, String targetType, Long targetId, String keyword) {
        String kw = keyword == null ? null
                : (keyword.length() > 200 ? keyword.substring(0, 200) : keyword);
        try {
            executor.execute(() -> {
                try {
                    jdbcTemplate.update(
                            "INSERT INTO behavior_events (user_id, event_type, target_type, target_id, keyword) VALUES (?, ?, ?, ?, ?)",
                            userId, eventType, targetType, targetId, kw);
                } catch (Exception ignored) {
                    // 行为记录是旁路功能，失败不影响主流程
                }
            });
        } catch (Exception ignored) {
        }
    }
}
