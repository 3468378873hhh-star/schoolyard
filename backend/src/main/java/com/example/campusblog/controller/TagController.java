package com.example.campusblog.controller;

import com.example.campusblog.entity.Article;
import com.example.campusblog.entity.Tag;
import com.example.campusblog.entity.User;
import com.example.campusblog.service.ArticleService;
import com.example.campusblog.service.AuthService;
import com.example.campusblog.service.TagService;
import jakarta.servlet.http.HttpServletRequest;
import com.example.campusblog.util.LocalCache;
import com.fasterxml.jackson.core.type.TypeReference;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/tag")
public class TagController {

    private final TagService tagService;
    private final LocalCache localCache;
    private final AuthService authService;
    private final ArticleService articleService;

    public TagController(TagService tagService, LocalCache localCache,
                         AuthService authService, ArticleService articleService) {
        this.tagService = tagService;
        this.localCache = localCache;
        this.authService = authService;
        this.articleService = articleService;
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> create(@RequestBody Tag tag,
                                                      HttpServletRequest request) {
        Map<String, Object> result = new HashMap<>();
        // 标签新建/删除为管理操作（v2.6.0）：仅管理员（发布视频时标签由服务端自动创建，不受影响）
        if (!authService.isAdmin(authService.currentUser(request))) {
            result.put("success", false);
            result.put("message", "无权限：仅管理员可管理标签");
            return ResponseEntity.ok(result);
        }
        tag.setId(null);
        Tag savedTag = tagService.save(tag);
        if (savedTag != null) {
            localCache.invalidate(LocalCache.NS_TAG, LocalCache.NS_TAG_CLOUD);
        }
        if (savedTag != null) {
            result.put("success", true);
            result.put("data", savedTag);
        } else {
            result.put("success", false);
            result.put("message", "创建标签失败");
        }
        return ResponseEntity.ok(result);
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> getAll() {
        Map<String, Object> result = new HashMap<>();
        // 本地缓存 120s（v2.2.0）
        List<Tag> tags = localCache.getOrLoad(LocalCache.NS_TAG, "all", 120,
                new TypeReference<List<Tag>>() {
                }, tagService::getAll);
        result.put("success", true);
        result.put("data", tags);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> getById(@PathVariable Long id) {
        Map<String, Object> result = new HashMap<>();
        Tag tag = tagService.getById(id);
        if (tag != null) {
            result.put("success", true);
            result.put("data", tag);
        } else {
            result.put("success", false);
            result.put("message", "标签不存在");
        }
        return ResponseEntity.ok(result);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Object>> delete(@PathVariable Long id,
                                                      HttpServletRequest request) {
        Map<String, Object> result = new HashMap<>();
        if (!authService.isAdmin(authService.currentUser(request))) {
            result.put("success", false);
            result.put("message", "无权限：仅管理员可管理标签");
            return ResponseEntity.ok(result);
        }
        try {
            tagService.deleteById(id);
            localCache.invalidate(LocalCache.NS_TAG, LocalCache.NS_TAG_CLOUD,
                    LocalCache.NS_VIDEO_HOT, LocalCache.NS_VIDEO_RELATED);
            result.put("success", true);
            result.put("message", "删除成功");
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", "删除失败");
        }
        return ResponseEntity.ok(result);
    }

    @PostMapping("/bind/{articleId}")
    public ResponseEntity<Map<String, Object>> bindTags(@PathVariable Long articleId,
                                                        @RequestBody List<Long> tagIds,
                                                        HttpServletRequest request) {
        Map<String, Object> result = new HashMap<>();
        // 绑定标签（v2.6.0）：仅文章作者本人或管理员，防改他人文章标签
        Article article = articleService.getById(articleId);
        if (article == null) {
            result.put("success", false);
            result.put("message", "文章不存在");
            return ResponseEntity.ok(result);
        }
        User current = authService.currentUser(request);
        if (!authService.isOwnerOrAdmin(current, article.getAuthorId())) {
            result.put("success", false);
            result.put("message", "无权限：只能为自己的文章绑定标签");
            return ResponseEntity.ok(result);
        }
        try {
            tagService.bindTags(articleId, tagIds);
            // 绑定关系影响标签云计数
            localCache.invalidate(LocalCache.NS_TAG_CLOUD);
            result.put("success", true);
            result.put("message", "绑定成功");
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", "绑定失败");
        }
        return ResponseEntity.ok(result);
    }

    @GetMapping("/article/{articleId}")
    public ResponseEntity<Map<String, Object>> getTagsByArticleId(@PathVariable Long articleId) {
        Map<String, Object> result = new HashMap<>();
        List<Tag> tags = tagService.getTagsByArticleId(articleId);
        result.put("success", true);
        result.put("data", tags);
        return ResponseEntity.ok(result);
    }
}