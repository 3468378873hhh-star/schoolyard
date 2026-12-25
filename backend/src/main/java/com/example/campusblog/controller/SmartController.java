package com.example.campusblog.controller;

import com.example.campusblog.entity.Article;
import com.example.campusblog.mapper.ArticleMapper;
import com.example.campusblog.service.ArticleService;
import com.example.campusblog.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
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
    private final AuthService authService;

    public SmartController(ArticleMapper articleMapper, ArticleService articleService,
                           SmartService smartService, JdbcTemplate jdbcTemplate,
                           LocalCache localCache, AuthService authService) {
        this.articleMapper = articleMapper;
        this.articleService = articleService;
        this.smartService = smartService;
        this.jdbcTemplate = jdbcTemplate;
        this.localCache = localCache;
        this.authService = authService;
    }

    @GetMapping("/api/smart/article/{id}/summary")
    public ResponseEntity<Map<String, Object>> summary(@PathVariable Long id) {
        // 摘要缓存 300s（v2.5.0），文章更新时失效 NS_SMART
        Map<String, Object> data = localCache.getOrLoad(LocalCache.NS_SMART, "summary=" + id, 300,
                new TypeReference<Map<String, Object>>() {
                }, () -> {
                    Article article = articleMapper.selectById(id);
                    return article == null ? null : smartService.summarize(article);
                });
        if (data == null) {
            return Responses.fail("文章不存在");
        }
        return Responses.ok(data);
    }

    @GetMapping("/api/smart/article/{id}/sentiment")
    public ResponseEntity<Map<String, Object>> sentiment(@PathVariable Long id) {
        // 情感缓存 60s（v2.5.0），新评论时失效 NS_SMART
        Map<String, Object> data = localCache.getOrLoad(LocalCache.NS_SMART, "sentiment=" + id, 60,
                new TypeReference<Map<String, Object>>() {
                }, () -> articleMapper.selectById(id) == null ? null : smartService.sentiment(id));
        if (data == null) {
            return Responses.fail("文章不存在");
        }
        return Responses.ok(data);
    }

    /** 相关文章（v2.5.0）：同分类/共同标签，文末推荐用，缓存 120s */
    @GetMapping("/api/smart/article/{id}/related")
    public ResponseEntity<Map<String, Object>> related(
            @PathVariable Long id,
            @RequestParam(defaultValue = "4") int limit) {
        int lim = Math.max(1, Math.min(limit, 12));
        List<Article> related = localCache.getOrLoad(LocalCache.NS_SMART,
                "related=" + id + "&limit=" + lim, 120,
                new TypeReference<List<Article>>() {
                }, () -> {
                    Article article = articleMapper.selectById(id);
                    if (article == null) {
                        return null;
                    }
                    List<Article> list = smartService.relatedArticles(article, lim);
                    articleService.fillAuthorInfo(list);
                    return list;
                });
        if (related == null) {
            return Responses.fail("文章不存在");
        }
        return Responses.ok(related);
    }

    @GetMapping("/api/smart/recommend")
    public ResponseEntity<Map<String, Object>> recommend(
            @RequestParam(required = false) Long userId,
            @RequestParam(defaultValue = "8") int limit,
            HttpServletRequest request) {
        // 推荐画像只认登录态（v2.6.0），忽略参数 userId
        userId = authService.currentUserId(request);
        // 游客冷启动推荐缓存 60s（v2.5.0）：无个性化状态可共享；
        // 登录用户走实时计算（候选已瘦身不查正文）
        if (userId == null) {
            int lim = Math.max(1, Math.min(limit, 20));
            Map<String, Object> cached = localCache.getOrLoad(LocalCache.NS_RECOMMEND,
                    "guest&limit=" + lim, 60,
                    new TypeReference<Map<String, Object>>() {
                    }, () -> doRecommend(null, lim));
            return ResponseEntity.ok(cached);
        }
        return ResponseEntity.ok(doRecommend(userId, limit));
    }

    private Map<String, Object> doRecommend(Long userId, int limit) {
        Map<String, Object> result = smartService.recommend(userId, limit);
        @SuppressWarnings("unchecked")
        List<Article> articles = (List<Article>) result.get("articles");
        articleService.fillAuthorInfo(articles);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", true);
        body.put("data", articles);
        body.put("reasons", result.get("reasons"));
        body.put("scores", result.get("scores"));
        return body;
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
