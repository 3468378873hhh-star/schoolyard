package com.example.campusblog.service;

import com.example.campusblog.entity.Follow;
import com.example.campusblog.entity.Notification;
import com.example.campusblog.mapper.FollowMapper;
import com.example.campusblog.config.SchemaMigrator;
import com.example.campusblog.mapper.NotificationMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 站内通知服务（v2.0.0）。
 * 类型：comment / reply / like / favorite / follow / subscription。
 * 自己触发自己不产生通知；通知失败不影响主流程。
 */
@Service
public class NotificationService {

    private final NotificationMapper notificationMapper;
    private final FollowMapper followMapper;
    private final JdbcTemplate jdbcTemplate;
    private final SchemaMigrator schemaMigrator;

    public NotificationService(NotificationMapper notificationMapper, FollowMapper followMapper,
                               JdbcTemplate jdbcTemplate, SchemaMigrator schemaMigrator) {
        this.notificationMapper = notificationMapper;
        this.followMapper = followMapper;
        this.jdbcTemplate = jdbcTemplate;
        this.schemaMigrator = schemaMigrator;
    }

    /**
     * 给 userId（接收者）发一条通知，actorId 为触发者。
     * 接收者为空、或接收者与触发者相同（自己触发自己）时跳过。
     */
    public void notify(Long userId, Long actorId, String type, String title,
                       String content, String targetType, Long targetId) {
        notify(userId, actorId, type, title, content, targetType, targetId, null);
    }

    /** 带评论锚点的通知（v2.7.0）：点击直达文章并高亮该评论 */
    public void notify(Long userId, Long actorId, String type, String title,
                       String content, String targetType, Long targetId, Long commentId) {
        if (userId == null || userId.equals(actorId)) {
            return;
        }
        try {
            Notification n = new Notification();
            n.setUserId(userId);
            n.setActorId(actorId);
            n.setType(type);
            n.setTitle(title);
            n.setContent(content);
            n.setTargetType(targetType);
            n.setTargetId(targetId);
            n.setIsRead(0);
            notificationMapper.insert(n);
            if (commentId != null && n.getId() != null) {
                schemaMigrator.ensureNotificationExtras();
                jdbcTemplate.update("UPDATE notifications SET comment_id = ? WHERE id = ?",
                        commentId, n.getId());
            }
        } catch (Exception ignored) {
            // 通知是旁路功能，失败不影响主流程
        }
    }

    /** 给 authorId 的所有关注者发 subscription（订阅更新）通知 */
    public void notifyFollowers(Long authorId, String title, String content,
                                String targetType, Long targetId) {
        if (authorId == null) {
            return;
        }
        try {
            List<Follow> followers = followMapper.findByFollowId(authorId);
            for (Follow f : followers) {
                notify(f.getUserId(), authorId, "subscription", title, content, targetType, targetId);
            }
        } catch (Exception ignored) {
            // 同上，旁路功能
        }
    }
}
