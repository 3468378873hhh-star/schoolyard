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
import com.example.campusblog.util.Responses;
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

    public NotificationController(NotificationMapper notificationMapper, UserMapper userMapper,
                                  AuthService authService) {
        this.notificationMapper = notificationMapper;
        this.userMapper = userMapper;
        this.authService = authService;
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
        IPage<Notification> result = notificationMapper.selectPage(new Page<>(page, size), wrapper);
        fillActors(result.getRecords());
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
        return Responses.ok(Map.of("count", count == null ? 0 : count));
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
