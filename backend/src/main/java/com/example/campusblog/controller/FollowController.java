package com.example.campusblog.controller;

import com.example.campusblog.entity.Follow;
import com.example.campusblog.service.FollowService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/follow")
public class FollowController {

    private final FollowService followService;

    public FollowController(FollowService followService) {
        this.followService = followService;
    }

    @PostMapping("/{followId}")
    public ResponseEntity<Map<String, Object>> follow(@RequestAttribute(value = "userId", required = false) Long userId, @PathVariable Long followId) {
        Map<String, Object> result = new HashMap<>();
        
        if (userId == null) {
            userId = 1L;
        }
        
        try {
            followService.follow(userId, followId);
            result.put("success", true);
            result.put("message", "关注成功");
        } catch (RuntimeException e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        
        return ResponseEntity.ok(result);
    }

    @DeleteMapping("/{followId}")
    public ResponseEntity<Map<String, Object>> unfollow(@RequestAttribute(value = "userId", required = false) Long userId, @PathVariable Long followId) {
        Map<String, Object> result = new HashMap<>();
        
        if (userId == null) {
            userId = 1L;
        }
        
        try {
            followService.unfollow(userId, followId);
            result.put("success", true);
            result.put("message", "取消关注成功");
        } catch (RuntimeException e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        
        return ResponseEntity.ok(result);
    }

    @GetMapping("/status/{followId}")
    public ResponseEntity<Map<String, Object>> isFollowing(@RequestAttribute(value = "userId", required = false) Long userId, @PathVariable Long followId) {
        Map<String, Object> result = new HashMap<>();
        
        if (userId == null) {
            userId = 1L;
        }
        
        boolean status = followService.isFollowing(userId, followId);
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