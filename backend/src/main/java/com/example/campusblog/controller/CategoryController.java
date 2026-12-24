package com.example.campusblog.controller;

import com.example.campusblog.entity.Category;
import com.example.campusblog.service.CategoryService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/category")
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> list() {
        Map<String, Object> result = new HashMap<>();
        List<Category> categories = categoryService.list();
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
    public ResponseEntity<Map<String, Object>> create(@RequestBody Category category) {
        Map<String, Object> result = new HashMap<>();
        boolean success = categoryService.save(category);
        result.put("success", success);
        result.put("message", success ? "创建成功" : "创建失败");
        return ResponseEntity.ok(result);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Map<String, Object>> update(@PathVariable Long id, @RequestBody Category category) {
        Map<String, Object> result = new HashMap<>();
        category.setId(id);
        
        boolean success = categoryService.updateById(category);
        result.put("success", success);
        result.put("message", success ? "更新成功" : "更新失败");
        return ResponseEntity.ok(result);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Object>> delete(@PathVariable Long id) {
        Map<String, Object> result = new HashMap<>();
        
        boolean success = categoryService.removeById(id);
        result.put("success", success);
        result.put("message", success ? "删除成功" : "删除失败");
        return ResponseEntity.ok(result);
    }
}