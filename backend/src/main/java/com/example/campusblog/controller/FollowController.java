package com.example.campusblog.controller;

import com.example.campusblog.entity.Follow;
import com.example.campusblog.service.BehaviorService;
import com.example.campusblog.service.FollowService;
import com.example.campusblog.service.NotificationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/follow")
public class FollowController {

    private final FollowService followService;
    private final NotificationService notificationService;
    private final BehaviorService behaviorService;

    public FollowController(FollowService followService, NotificationService notificationService,
                            BehaviorService behaviorService) {
        this.followService = followService;
        this.notificationService = notificationService;
        this.behaviorService = behaviorService;
    }

    /**
     * 解析当前用户 id：优先 query 参数 userId（v2.0.0，前端 localStorage 存 user 后以 query 传入），
     * 其次请求属性（兼容旧逻辑），缺省 1L。
     */
    private Long resolveUserId(Long queryUserId, Long attributeUserId) {
        if (queryUserId != null) {
            return queryUserId;
        }
        if (attributeUserId != null) {
            return attributeUserId;
        }
        return 1L;
    }

    @PostMapping("/{followId}")
    public ResponseEntity<Map<String, Object>> follow(
            @RequestParam(required = false) Long userId,
            @RequestAttribute(value = "userId", required = false) Long attributeUserId,
            @PathVariable Long followId) {
        Map<String, Object> result = new HashMap<>();
        Long currentUserId = resolveUserId(userId, attributeUserId);

        try {
            followService.follow(currentUserId, followId);
            result.put("success", true);
            result.put("message", "关注成功");
            // 通知被关注者（v2.0.0）
            notificationService.notify(followId, currentUserId, "follow",
                    "有人关注了你", null, "user", currentUserId);
            behaviorService.record(currentUserId, "follow", "user", followId);
        } catch (RuntimeException e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        }

        return ResponseEntity.ok(result);
    }

    @DeleteMapping("/{followId}")
    public ResponseEntity<Map<String, Object>> unfollow(
            @RequestParam(required = false) Long userId,
            @RequestAttribute(value = "userId", required = false) Long attributeUserId,
            @PathVariable Long followId) {
        Map<String, Object> result = new HashMap<>();
        Long currentUserId = resolveUserId(userId, attributeUserId);

        try {
            followService.unfollow(currentUserId, followId);
            result.put("success", true);
            result.put("message", "取消关注成功");
        } catch (RuntimeException e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        }

        return ResponseEntity.ok(result);
    }

    @GetMapping("/status/{followId}")
    public ResponseEntity<Map<String, Object>> isFollowing(
            @RequestParam(required = false) Long userId,
            @RequestAttribute(value = "userId", required = false) Long attributeUserId,
            @PathVariable Long followId) {
        Map<String, Object> result = new HashMap<>();
        Long currentUserId = resolveUserId(userId, attributeUserId);

        boolean status = followService.isFollowing(currentUserId, followId);
        result.put("success", true);
        result.put("data", status);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/count/following/{userId}")
    public ResponseEntity<Map<String, Object>> countFollowings(@PathVariable Long userId) {
        Map<String, Object> result = new HashMap<>();
        int count = followService.countFollowings(userId);
        result.put("success", true);
        result.put("data", count);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/count/followers/{userId}")
    public ResponseEntity<Map<String, Object>> countFollowers(@PathVariable Long userId) {
        Map<String, Object> result = new HashMap<>();
        int count = followService.countFollowers(userId);
        result.put("success", true);
        result.put("data", count);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/following/{userId}")
    public ResponseEntity<Map<String, Object>> getFollowings(@PathVariable Long userId) {
        Map<String, Object> result = new HashMap<>();
        List<Follow> followings = followService.getFollowings(userId);
        result.put("success", true);
        result.put("data", followings);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/followers/{userId}")
    public ResponseEntity<Map<String, Object>> getFollowers(@PathVariable Long userId) {
        Map<String, Object> result = new HashMap<>();
        List<Follow> followers = followService.getFollowers(userId);
        result.put("success", true);
        result.put("data", followers);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/stats/{userId}")
    public ResponseEntity<Map<String, Object>> getStats(@PathVariable Long userId) {
        Map<String, Object> result = new HashMap<>();
        Map<String, Object> stats = new HashMap<>();
        stats.put("followings", followService.countFollowings(userId));
        stats.put("followers", followService.countFollowers(userId));
        result.put("success", true);
        result.put("data", stats);
        return ResponseEntity.ok(result);
    }
}
