package com.example.campusblog.controller;

import com.example.campusblog.entity.Article;
import com.example.campusblog.mapper.ArticleMapper;
import com.example.campusblog.service.ArticleService;
import com.example.campusblog.service.SmartService;
import com.example.campusblog.util.LocalCache;
import com.fasterxml.jackson.core.type.TypeReference;
import com.example.campusblog.util.Responses;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 本地智能接口（v2.0.0 新增）：摘要 / 情感分析 / 推荐 / 标签云。
 * 全部本地算法，无外部 LLM 调用（预留说明见 SmartService）。
 */
@RestController
public class SmartController {

    private final ArticleMapper articleMapper;
    private final ArticleService articleService;
    private final SmartService smartService;
    private final JdbcTemplate jdbcTemplate;
    private final LocalCache localCache;

    public SmartController(ArticleMapper articleMapper, ArticleService articleService,
                           SmartService smartService, JdbcTemplate jdbcTemplate,
                           LocalCache localCache) {
        this.articleMapper = articleMapper;
        this.articleService = articleService;
        this.smartService = smartService;
        this.jdbcTemplate = jdbcTemplate;
        this.localCache = localCache;
    }

    @GetMapping("/api/smart/article/{id}/summary")
    public ResponseEntity<Map<String, Object>> summary(@PathVariable Long id) {
        Article article = articleMapper.selectById(id);
        if (article == null) {
            return Responses.fail("文章不存在");
        }
        return Responses.ok(smartService.summarize(article));
    }

    @GetMapping("/api/smart/article/{id}/sentiment")
    public ResponseEntity<Map<String, Object>> sentiment(@PathVariable Long id) {
        Article article = articleMapper.selectById(id);
        if (article == null) {
            return Responses.fail("文章不存在");
        }
        return Responses.ok(smartService.sentiment(id));
    }

    @GetMapping("/api/smart/recommend")
    public ResponseEntity<Map<String, Object>> recommend(
            @RequestParam(required = false) Long userId,
            @RequestParam(defaultValue = "8") int limit) {
        Map<String, Object> result = smartService.recommend(userId, limit);
        @SuppressWarnings("unchecked")
        List<Article> articles = (List<Article>) result.get("articles");
        articleService.fillAuthorInfo(articles);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", true);
        body.put("data", articles);
        body.put("reasons", result.get("reasons"));
        body.put("scores", result.get("scores"));
        return ResponseEntity.ok(body);
    }

    /** 标签云：文章 + 视频标签使用计数（本地缓存 120s，v2.2.0） */
    @GetMapping("/api/tag/cloud")
    public ResponseEntity<Map<String, Object>> tagCloud() {
        List<Map<String, Object>> data = localCache.getOrLoad(LocalCache.NS_TAG_CLOUD, "all", 120,
                new TypeReference<List<Map<String, Object>>>() {
                }, this::loadTagCloud);
        return Responses.ok(data);
    }

    private List<Map<String, Object>> loadTagCloud() {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT t.id AS id, t.name AS name, t.color AS color, "
                        + "((SELECT COUNT(*) FROM article_tags at WHERE at.tag_id = t.id) "
                        + "+ (SELECT COUNT(*) FROM video_tags vt WHERE vt.tag_id = t.id)) AS count "
                        + "FROM tags t WHERE t.status = 1 ORDER BY count DESC, t.id ASC");
        List<Map<String, Object>> data = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", ((Number) row.get("id")).longValue());
            item.put("name", row.get("name"));
            item.put("color", row.get("color"));
            item.put("count", ((Number) row.get("count")).longValue());
            data.add(item);
        }
        return data;
    }
}
