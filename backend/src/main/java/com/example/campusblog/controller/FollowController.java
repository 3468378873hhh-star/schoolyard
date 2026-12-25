package com.example.campusblog.controller;

import com.example.campusblog.entity.Follow;
import com.example.campusblog.entity.User;
import com.example.campusblog.service.AuthService;
import com.example.campusblog.service.BehaviorService;
import jakarta.servlet.http.HttpServletRequest;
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
    private final AuthService authService;

    public FollowController(FollowService followService, NotificationService notificationService,
                            BehaviorService behaviorService, AuthService authService) {
        this.followService = followService;
        this.notificationService = notificationService;
        this.behaviorService = behaviorService;
        this.authService = authService;
    }

    /**
     * 当前用户取自登录态（v2.6.0）：此前用 query 参数 userId、缺省甚至默认 1L（管理员），
     * 未登录也能冒充任意用户关注/取关。关注/粉丝列表本身是公开资料（个人主页展示），保持公开。
     */
    private User currentUser(HttpServletRequest request) {
        return authService.currentUser(request);
    }

    @PostMapping("/{followId}")
    public ResponseEntity<Map<String, Object>> follow(
            @RequestParam(required = false) Long userId,
            @PathVariable Long followId,
            HttpServletRequest request) {
        Map<String, Object> result = new HashMap<>();
        User current = currentUser(request);
        if (current == null) {
            result.put("success", false);
            result.put("message", "请先登录后再关注");
            return ResponseEntity.ok(result);
        }
        Long currentUserId = current.getId();

        try {
            boolean created = followService.follow(currentUserId, followId);
            result.put("success", true);
            result.put("message", "关注成功");
            if (created) {
                // 仅新建关注时通知/记录，重复关注（幂等）不重复打扰
                notificationService.notify(followId, currentUserId, "follow",
                        "有人关注了你", null, "user", currentUserId);
                behaviorService.record(currentUserId, "follow", "user", followId);
            }
        } catch (RuntimeException e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        }

        return ResponseEntity.ok(result);
    }

    @DeleteMapping("/{followId}")
    public ResponseEntity<Map<String, Object>> unfollow(
            @RequestParam(required = false) Long userId,
            @PathVariable Long followId,
            HttpServletRequest request) {
        Map<String, Object> result = new HashMap<>();
        User current = currentUser(request);
        if (current == null) {
            result.put("success", false);
            result.put("message", "请先登录后再操作");
            return ResponseEntity.ok(result);
        }
        Long currentUserId = current.getId();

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
            @PathVariable Long followId,
            HttpServletRequest request) {
        Map<String, Object> result = new HashMap<>();
        Long currentUserId = authService.currentUserId(request);

        boolean status = currentUserId != null
                && followService.isFollowing(currentUserId, followId);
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
