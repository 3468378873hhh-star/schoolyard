package com.example.campusblog.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.campusblog.entity.Notification;
import com.example.campusblog.entity.User;
import com.example.campusblog.mapper.NotificationMapper;
import com.example.campusblog.mapper.UserMapper;
import com.example.campusblog.service.AuthService;
import com.example.campusblog.config.SchemaMigrator;
import com.example.campusblog.util.Responses;
import org.springframework.jdbc.core.JdbcTemplate;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 站内通知接口（v2.0.0 新增）。
 * type 支持单类型 comment/reply/like/favorite/follow/subscription，
 * 以及分组 interaction=like+favorite、update=subscription。
 */
@RestController
@RequestMapping("/api/notification")
public class NotificationController {

    private final NotificationMapper notificationMapper;
    private final UserMapper userMapper;
    private final AuthService authService;
    private final JdbcTemplate jdbcTemplate;
    private final SchemaMigrator schemaMigrator;

    public NotificationController(NotificationMapper notificationMapper, UserMapper userMapper,
                                  AuthService authService, JdbcTemplate jdbcTemplate,
                                  SchemaMigrator schemaMigrator) {
        this.notificationMapper = notificationMapper;
        this.userMapper = userMapper;
        this.authService = authService;
        this.jdbcTemplate = jdbcTemplate;
        this.schemaMigrator = schemaMigrator;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> list(
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) String type,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            HttpServletRequest request) {
        // 通知只能读自己的（v2.6.0）：以登录态为准，忽略参数 userId
        userId = authService.currentUserId(request);
        if (userId == null) {
            return Responses.fail("请先登录后查看通知");
        }
        LambdaQueryWrapper<Notification> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Notification::getUserId, userId);
        if (type != null && !type.isBlank()) {
            switch (type.trim()) {
                case "interaction" -> wrapper.in(Notification::getType, List.of("like", "favorite"));
                case "update" -> wrapper.eq(Notification::getType, "subscription");
                default -> wrapper.eq(Notification::getType, type.trim());
            }
        }
        wrapper.orderByDesc(Notification::getCreatedAt);
        page = Math.max(1, Math.min(page, 10000));
        size = Math.max(1, Math.min(size, 50));
        IPage<Notification> result = notificationMapper.selectPage(new Page<>(page, size), wrapper);
        fillActors(result.getRecords());
        fillCommentIds(result.getRecords());
        Map<String, Object> body = new HashMap<>();
        body.put("success", true);
        body.put("data", result.getRecords());
        body.put("total", result.getTotal());
        body.put("page", result.getCurrent());
        body.put("size", result.getSize());
        body.put("pages", result.getPages());
        return ResponseEntity.ok(body);
    }

    @GetMapping("/unread-count")
    public ResponseEntity<Map<String, Object>> unreadCount(@RequestParam(required = false) Long userId,
                                                           HttpServletRequest request) {
        userId = authService.currentUserId(request);
        if (userId == null) {
            return Responses.ok(Map.of("count", 0));
        }
        Long count = notificationMapper.selectCount(new LambdaQueryWrapper<Notification>()
                .eq(Notification::getUserId, userId)
                .eq(Notification::getIsRead, 0));
        // 分组未读计数（v2.7.0）：真实 GROUP BY 聚合，前端 Tab 角标与之同源
        Map<String, Long> groups = new java.util.LinkedHashMap<>();
        groups.put("all", count == null ? 0L : count);
        groups.put("comment", 0L);
        groups.put("reply", 0L);
        groups.put("interaction", 0L);
        groups.put("follow", 0L);
        groups.put("update", 0L);
        try {
            jdbcTemplate.query(
                    "SELECT type, COUNT(*) AS cnt FROM notifications "
                            + "WHERE user_id = ? AND is_read = 0 GROUP BY type",
                    rs -> {
                        String type = rs.getString("type");
                        long cnt = rs.getLong("cnt");
                        switch (type == null ? "" : type) {
                            case "comment" -> groups.merge("comment", cnt, Long::sum);
                            case "reply" -> groups.merge("reply", cnt, Long::sum);
                            case "like", "favorite" -> groups.merge("interaction", cnt, Long::sum);
                            case "follow" -> groups.merge("follow", cnt, Long::sum);
                            case "subscription" -> groups.merge("update", cnt, Long::sum);
                            default -> {
                            }
                        }
                    }, userId);
        } catch (Exception ignored) {
            // 聚合失败时只给总数，角标降级不编造
        }
        Map<String, Object> data = new HashMap<>();
        data.put("count", count == null ? 0 : count);
        data.put("groups", groups);
        return Responses.ok(data);
    }

    /** 批量已读：body {userId, ids:[...]} 或 {userId, all:true} */
    @PostMapping("/read")
    public ResponseEntity<Map<String, Object>> read(@RequestBody Map<String, Object> body,
                                                    HttpServletRequest request) {
        // 只能标记自己的通知已读（v2.6.0）：以登录态为准，忽略请求体 userId
        Long userId = authService.currentUserId(request);
        if (userId == null) {
            return Responses.fail("请先登录后再操作");
        }
        LambdaUpdateWrapper<Notification> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(Notification::getUserId, userId)
                .eq(Notification::getIsRead, 0)
                .set(Notification::getIsRead, 1);
        if (!Boolean.TRUE.equals(body.get("all"))) {
            Object idsObj = body.get("ids");
            if (!(idsObj instanceof List<?> ids) || ids.isEmpty()) {
                return Responses.fail("缺少 ids 或 all 参数");
            }
            List<Long> idList = ids.stream()
                    .filter(Objects::nonNull)
                    .map(v -> v instanceof Number n ? n.longValue() : Long.parseLong(v.toString()))
                    .collect(Collectors.toList());
            wrapper.in(Notification::getId, idList);
        }
        notificationMapper.update(null, wrapper);
        return Responses.ok("已标记为已读", null);
    }

    /** 批量填充评论锚点（v2.7.0）：点击通知直达并高亮评论 */
    private void fillCommentIds(List<Notification> notifications) {
        if (notifications.isEmpty()) {
            return;
        }
        schemaMigrator.ensureNotificationExtras();
        List<Long> ids = notifications.stream().map(Notification::getId)
                .filter(Objects::nonNull).distinct().collect(Collectors.toList());
        String placeholders = String.join(",",
                java.util.Collections.nCopies(ids.size(), "?"));
        Map<Long, Long> map = new HashMap<>();
        try {
            jdbcTemplate.query("SELECT id, comment_id FROM notifications WHERE id IN ("
                            + placeholders + ")",
                    rs -> {
                        long cid = rs.getLong("comment_id");
                        if (!rs.wasNull()) {
                            map.put(rs.getLong("id"), cid);
                        }
                    }, ids.toArray());
        } catch (Exception ignored) {
        }
        notifications.forEach(n -> n.setCommentId(map.get(n.getId())));
    }

    private void fillActors(List<Notification> notifications) {
        List<Long> actorIds = notifications.stream().map(Notification::getActorId)
                .filter(Objects::nonNull).distinct().collect(Collectors.toList());
        if (actorIds.isEmpty()) {
            return;
        }
        Map<Long, User> actors = userMapper.selectBatchIds(actorIds).stream()
                .collect(Collectors.toMap(User::getId, u -> u));
        for (Notification n : notifications) {
            User actor = actors.get(n.getActorId());
            if (actor != null) {
                n.setActorName(actor.getNickname() != null ? actor.getNickname() : actor.getUsername());
                n.setActorAvatar(actor.getAvatar());
            }
        }
    }
}
