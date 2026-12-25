package com.example.campusblog.controller;

import com.example.campusblog.entity.Category;
import com.example.campusblog.service.AuthService;
import com.example.campusblog.service.CategoryService;
import jakarta.servlet.http.HttpServletRequest;
import com.example.campusblog.util.LocalCache;
import com.fasterxml.jackson.core.type.TypeReference;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/category")
public class CategoryController {

    private final CategoryService categoryService;
    private final LocalCache localCache;
    private final AuthService authService;

    public CategoryController(CategoryService categoryService, LocalCache localCache,
                              AuthService authService) {
        this.categoryService = categoryService;
        this.localCache = localCache;
        this.authService = authService;
    }

    /** 分类增删改为管理操作（v2.6.0）：仅管理员 */
    private boolean isAdmin(HttpServletRequest request) {
        return authService.isAdmin(authService.currentUser(request));
    }

    /** 分类增删改后失效：分类列表 + 按分类筛选的文章/视频热点缓存 */
    private void invalidateCaches() {
        localCache.invalidate(LocalCache.NS_CATEGORY, LocalCache.NS_ARTICLE_HOT,
                LocalCache.NS_VIDEO_HOT, LocalCache.NS_VIDEO_RELATED);
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> list() {
        Map<String, Object> result = new HashMap<>();
        // 本地缓存 120s（v2.2.0）：健康检查也打此接口，缓存后不打 DB
        List<Category> categories = localCache.getOrLoad(LocalCache.NS_CATEGORY, "all", 120,
                new TypeReference<List<Category>>() {
                }, categoryService::list);
        result.put("success", true);
        result.put("data", categories);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> getById(@PathVariable Long id) {
        Map<String, Object> result = new HashMap<>();
        Category category = categoryService.getById(id);
        
        if (category != null) {
            result.put("success", true);
            result.put("data", category);
        } else {
            result.put("success", false);
            result.put("message", "分类不存在");
        }
        
        return ResponseEntity.ok(result);
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> create(@RequestBody Category category,
                                                      HttpServletRequest request) {
        Map<String, Object> result = new HashMap<>();
        if (!isAdmin(request)) {
            result.put("success", false);
            result.put("message", "无权限：仅管理员可管理分类");
            return ResponseEntity.ok(result);
        }
        category.setId(null);
        boolean success = categoryService.save(category);
        if (success) {
            invalidateCaches();
        }
        result.put("success", success);
        result.put("message", success ? "创建成功" : "创建失败");
        return ResponseEntity.ok(result);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Map<String, Object>> update(@PathVariable Long id, @RequestBody Category category,
                                                      HttpServletRequest request) {
        Map<String, Object> result = new HashMap<>();
        if (!isAdmin(request)) {
            result.put("success", false);
            result.put("message", "无权限：仅管理员可管理分类");
            return ResponseEntity.ok(result);
        }
        category.setId(id);
        
        boolean success = categoryService.updateById(category);
        if (success) {
            invalidateCaches();
        }
        result.put("success", success);
        result.put("message", success ? "更新成功" : "更新失败");
        return ResponseEntity.ok(result);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Object>> delete(@PathVariable Long id,
                                                      HttpServletRequest request) {
        Map<String, Object> result = new HashMap<>();
        if (!isAdmin(request)) {
            result.put("success", false);
            result.put("message", "无权限：仅管理员可管理分类");
            return ResponseEntity.ok(result);
        }

        boolean success = categoryService.removeById(id);
        if (success) {
            invalidateCaches();
        }
        result.put("success", success);
        result.put("message", success ? "删除成功" : "删除失败");
        return ResponseEntity.ok(result);
    }
}