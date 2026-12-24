package com.example.campusblog.controller;

import com.example.campusblog.entity.Comment;
import com.example.campusblog.service.CommentService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/comment")
public class CommentController {

    private final CommentService commentService;

    public CommentController(CommentService commentService) {
        this.commentService = commentService;
    }

    @GetMapping("/article/{articleId}")
    public ResponseEntity<Map<String, Object>> listByArticleId(@PathVariable Long articleId) {
        Map<String, Object> result = new HashMap<>();
        List<Comment> comments = commentService.findByArticleId(articleId);
        result.put("success", true);
        result.put("data", comments);
        return ResponseEntity.ok(result);
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> create(@RequestBody Comment comment) {
        Map<String, Object> result = new HashMap<>();
        comment.setParentId(comment.getParentId() == null ? 0L : comment.getParentId());
        comment.setStatus(1);
        
        boolean success = commentService.save(comment);
        result.put("success", success);
        result.put("message", success ? "评论成功" : "评论失败");
        return ResponseEntity.ok(result);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Object>> delete(@PathVariable Long id) {
        Map<String, Object> result = new HashMap<>();
        
        boolean success = commentService.removeById(id);
        result.put("success", success);
        result.put("message", success ? "删除成功" : "删除失败");
        return ResponseEntity.ok(result);
    }
}