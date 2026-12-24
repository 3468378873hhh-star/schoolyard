package com.example.campusblog.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.campusblog.entity.Article;
import com.example.campusblog.entity.Video;
import com.example.campusblog.mapper.ArticleMapper;
import com.example.campusblog.mapper.VideoMapper;
import com.example.campusblog.service.ArticleService;
import com.example.campusblog.service.BehaviorService;
import com.example.campusblog.service.VideoService;
import com.example.campusblog.util.Responses;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 搜索中心（v2.0.0 新增）：文章+视频统一搜索（多关键词、相关性排序）、
 * 搜索建议、热门搜索词。数据量小，相关性在内存打分。
 */
@RestController
@RequestMapping("/api/search")
public class SearchController {

    private final ArticleMapper articleMapper;
    private final VideoMapper videoMapper;
    private final ArticleService articleService;
    private final VideoService videoService;
    private final BehaviorService behaviorService;
    private final JdbcTemplate jdbcTemplate;

    public SearchController(ArticleMapper articleMapper, VideoMapper videoMapper,
                            ArticleService articleService, VideoService videoService,
                            BehaviorService behaviorService, JdbcTemplate jdbcTemplate) {
        this.articleMapper = articleMapper;
        this.videoMapper = videoMapper;
        this.articleService = articleService;
        this.videoService = videoService;
        this.behaviorService = behaviorService;
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> search(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Long tagId,
            @RequestParam(defaultValue = "relevance") String sort,
            @RequestParam(defaultValue = "all") String type,
            @RequestParam(required = false) Long userId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        List<String> words = splitWords(keyword);

        // 记录搜索日志与行为（旁路，失败不影响搜索）
        if (keyword != null && !keyword.isBlank()) {
            try {
                jdbcTemplate.update("INSERT INTO search_logs (keyword, user_id) VALUES (?, ?)",
                        keyword.trim().length() > 200 ? keyword.trim().substring(0, 200) : keyword.trim(),
                        userId);
            } catch (Exception ignored) {
            }
            behaviorService.record(userId, "search", null, null, keyword.trim());
        }

        List<Article> articles = new ArrayList<>();
        List<Video> videos = new ArrayList<>();

        if (!"video".equals(type)) {
            LambdaQueryWrapper<Article> aw = new LambdaQueryWrapper<Article>()
                    .eq(Article::getStatus, 1)
                    .eq(categoryId != null, Article::getCategoryId, categoryId)
                    .last("LIMIT 500");
            if (tagId != null) {
                List<Long> ids = jdbcTemplate.queryForList(
                        "SELECT article_id FROM article_tags WHERE tag_id = ?", Long.class, tagId);
                if (ids.isEmpty()) {
                    aw.eq(Article::getId, -1L);
                } else {
                    aw.in(Article::getId, ids);
                }
            }
            articles = articleMapper.selectList(aw).stream()
                    .filter(a -> words.isEmpty() || score(words, a.getTitle(), a.getSummary(), a.getContent()) > 0)
                    .collect(Collectors.toList());
            sortArticles(articles, words, sort);
        }
        if (!"article".equals(type)) {
            LambdaQueryWrapper<Video> vw = new LambdaQueryWrapper<Video>()
                    .eq(Video::getStatus, 1)
                    .eq(categoryId != null, Video::getCategoryId, categoryId)
                    .last("LIMIT 500");
            if (tagId != null) {
                List<Long> ids = jdbcTemplate.queryForList(
                        "SELECT video_id FROM video_tags WHERE tag_id = ?", Long.class, tagId);
                if (ids.isEmpty()) {
                    vw.eq(Video::getId, -1L);
                } else {
                    vw.in(Video::getId, ids);
                }
            }
            videos = videoMapper.selectList(vw).stream()
                    .filter(v -> words.isEmpty() || score(words, v.getTitle(), v.getDescription(), null) > 0)
                    .collect(Collectors.toList());
            sortVideos(videos, words, sort);
        }

        int total = articles.size() + videos.size();
        List<Article> pageArticles = slice(articles, page, size);
        List<Video> pageVideos = slice(videos, page, size);
        articleService.fillAuthorInfo(pageArticles);
        videoService.fillVideos(pageVideos, userId);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("articles", pageArticles);
        data.put("videos", pageVideos);
        data.put("total", total);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", true);
        body.put("data", data);
        body.put("total", total);
        body.put("page", page);
        body.put("size", size);
        return ResponseEntity.ok(body);
    }

    /** 搜索建议：匹配文章/视频标题与标签名，最多 8 条 */
    @GetMapping("/suggest")
    public ResponseEntity<Map<String, Object>> suggest(@RequestParam(required = false) String q) {
        if (q == null || q.isBlank()) {
            return Responses.ok(List.of());
        }
        String like = "%" + q.trim() + "%";
        Set<String> suggestions = new LinkedHashSet<>();
        suggestions.addAll(jdbcTemplate.queryForList(
                "SELECT title FROM articles WHERE status = 1 AND title LIKE ? ORDER BY view_count DESC LIMIT 8",
                String.class, like));
        suggestions.addAll(jdbcTemplate.queryForList(
                "SELECT title FROM videos WHERE status = 1 AND title LIKE ? ORDER BY view_count DESC LIMIT 8",
                String.class, like));
        suggestions.addAll(jdbcTemplate.queryForList(
                "SELECT name FROM tags WHERE status = 1 AND name LIKE ? LIMIT 8",
                String.class, like));
        return Responses.ok(suggestions.stream().limit(8).collect(Collectors.toList()));
    }

    /** 热门搜索：近 30 天 search_logs 聚合，无数据时给默认词 */
    @GetMapping("/hot")
    public ResponseEntity<Map<String, Object>> hot() {
        java.sql.Timestamp since = java.sql.Timestamp.valueOf(
                java.time.LocalDateTime.now().minusDays(30));
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT keyword, COUNT(*) AS count FROM search_logs "
                        + "WHERE created_at >= ? "
                        + "GROUP BY keyword ORDER BY count DESC LIMIT 10", since);
        List<Map<String, Object>> data = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("keyword", row.get("keyword"));
            item.put("count", ((Number) row.get("count")).longValue());
            data.add(item);
        }
        if (data.isEmpty()) {
            for (String word : List.of("校园", "Vue", "Java", "视频")) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("keyword", word);
                item.put("count", 0);
                data.add(item);
            }
        }
        return Responses.ok(data);
    }

    private List<String> splitWords(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return List.of();
        }
        return List.of(keyword.trim().split("\\s+"));
    }

    /** 相关性打分：标题命中权重最高，其次摘要/简介，最后正文 */
    private int score(List<String> words, String title, String summary, String content) {
        int score = 0;
        for (String w : words) {
            String lw = w.toLowerCase();
            if (title != null && title.toLowerCase().contains(lw)) {
                score += 10;
            }
            if (summary != null && summary.toLowerCase().contains(lw)) {
                score += 5;
            }
            if (content != null && content.toLowerCase().contains(lw)) {
                score += 2;
            }
        }
        return score;
    }

    private void sortArticles(List<Article> articles, List<String> words, String sort) {
        switch (sort == null ? "relevance" : sort) {
            case "latest" -> articles.sort(Comparator.comparing(Article::getCreatedAt,
                    Comparator.nullsLast(Comparator.naturalOrder())).reversed());
            case "hot" -> articles.sort(Comparator.comparingInt(
                    (Article a) -> nz(a.getViewCount()) + nz(a.getLikeCount()) * 5).reversed());
            case "likes" -> articles.sort(Comparator.comparingInt(
                    (Article a) -> nz(a.getLikeCount())).reversed());
            default -> articles.sort(Comparator.comparingInt(
                    (Article a) -> score(words, a.getTitle(), a.getSummary(), a.getContent())).reversed());
        }
    }

    private void sortVideos(List<Video> videos, List<String> words, String sort) {
        switch (sort == null ? "relevance" : sort) {
            case "latest" -> videos.sort(Comparator.comparing(Video::getCreatedAt,
                    Comparator.nullsLast(Comparator.naturalOrder())).reversed());
            case "hot" -> videos.sort(Comparator.comparingInt(
                    (Video v) -> nz(v.getViewCount()) + nz(v.getLikeCount()) * 5).reversed());
            case "likes" -> videos.sort(Comparator.comparingInt(
                    (Video v) -> nz(v.getLikeCount())).reversed());
            default -> videos.sort(Comparator.comparingInt(
                    (Video v) -> score(words, v.getTitle(), v.getDescription(), null)).reversed());
        }
    }

    private <T> List<T> slice(List<T> list, int page, int size) {
        int from = Math.min(Math.max(0, (page - 1) * size), list.size());
        int to = Math.min(from + Math.max(1, size), list.size());
        return new ArrayList<>(list.subList(from, to));
    }

    private int nz(Integer v) {
        return v == null ? 0 : v;
    }
}
