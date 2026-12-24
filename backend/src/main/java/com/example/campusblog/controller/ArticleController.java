package com.example.campusblog.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.campusblog.entity.Article;
import com.example.campusblog.service.ArticleService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/article")
public class ArticleController {

    private final ArticleService articleService;

    public ArticleController(ArticleService articleService) {
        this.articleService = articleService;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> list(
            @RequestParam(required = false) Long categoryId,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size) {
        // MyBatis-Plus 数据库分页（v1.2.0 前为内存 subList 分页）
        IPage<Article> result = articleService.pageArticles(categoryId, page, size);
        Map<String, Object> body = new HashMap<>();
        body.put("success", true);
        body.put("data", result.getRecords());
        body.put("total", result.getTotal());
        body.put("page", result.getCurrent());
        body.put("size", result.getSize());
        body.put("pages", result.getPages());
        return ResponseEntity.ok(body);
    }

    @GetMapping("/hot")
    public ResponseEntity<Map<String, Object>> hot(
            @RequestParam(defaultValue = "5") int limit) {
        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("data", articleService.hotArticles(limit));
        return ResponseEntity.ok(result);
    }

    @PostMapping("/{id}/like")
    public ResponseEntity<Map<String, Object>> like(@PathVariable Long id) {
        Map<String, Object> result = new HashMap<>();
        int likeCount = articleService.like(id);
        if (likeCount >= 0) {
            result.put("success", true);
            result.put("data", Map.of("id", id, "likeCount", likeCount));
        } else {
            result.put("success", false);
            result.put("message", "文章不存在");
        }
        return ResponseEntity.ok(result);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> getById(@PathVariable Long id) {
        Map<String, Object> result = new HashMap<>();
        Article article = articleService.findByIdWithView(id);
        
        if (article != null) {
            result.put("success", true);
            result.put("data", article);
        } else {
            result.put("success", false);
            result.put("message", "文章不存在");
        }
        
        return ResponseEntity.ok(result);
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> create(@RequestBody Article article) {
        Map<String, Object> result = new HashMap<>();
        article.setViewCount(0);
        article.setLikeCount(0);
        article.setCommentCount(0);
        
        boolean success = articleService.save(article);
        result.put("success", success);
        result.put("message", success ? "创建成功" : "创建失败");
        return ResponseEntity.ok(result);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Map<String, Object>> update(@PathVariable Long id, @RequestBody Article article) {
        Map<String, Object> result = new HashMap<>();
        article.setId(id);
        
        boolean success = articleService.updateById(article);
        result.put("success", success);
        result.put("message", success ? "更新成功" : "更新失败");
        return ResponseEntity.ok(result);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Object>> delete(@PathVariable Long id) {
        Map<String, Object> result = new HashMap<>();
        
        boolean success = articleService.removeById(id);
        result.put("success", success);
        result.put("message", success ? "删除成功" : "删除失败");
        return ResponseEntity.ok(result);
    }

    @GetMapping("/search")
    public ResponseEntity<Map<String, Object>> search(@RequestParam String keyword) {
        Map<String, Object> result = new HashMap<>();
        List<Article> articles = articleService.search(keyword);
        result.put("success", true);
        result.put("data", articles);
        return ResponseEntity.ok(result);
    }
}