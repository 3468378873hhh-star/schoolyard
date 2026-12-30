package com.example.campusblog.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.campusblog.entity.Article;
import com.example.campusblog.entity.User;
import com.example.campusblog.entity.Video;
import com.example.campusblog.mapper.ArticleMapper;
import com.example.campusblog.mapper.UserMapper;
import com.example.campusblog.mapper.VideoMapper;
import com.example.campusblog.service.AuthService;
import com.example.campusblog.util.Responses;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 动态流（v2.0.0 新增）：有关注者时返回关注作者的文章+视频混合流（按时间），
 * 否则返回发现流（热门文章+热门视频，按热度）。
 */
@RestController
@RequestMapping("/api/feed")
public class FeedController {

    private final ArticleMapper articleMapper;
    private final VideoMapper videoMapper;
    private final UserMapper userMapper;
    private final JdbcTemplate jdbcTemplate;
    private final AuthService authService;

    public FeedController(ArticleMapper articleMapper, VideoMapper videoMapper,
                          UserMapper userMapper, JdbcTemplate jdbcTemplate,
                          AuthService authService) {
        this.articleMapper = articleMapper;
        this.videoMapper = videoMapper;
        this.userMapper = userMapper;
        this.jdbcTemplate = jdbcTemplate;
        this.authService = authService;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> feed(
            @RequestParam(required = false) Long userId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            HttpServletRequest request) {
        // 关注流按登录用户生成（v2.6.0）；未登录返回发现流，忽略参数 userId
        userId = authService.currentUserId(request);
        page = Math.max(1, Math.min(page, 10000));
        size = Math.max(1, Math.min(size, 50));
        List<Long> followedIds = userId == null ? List.of()
                : jdbcTemplate.queryForList("SELECT follow_id FROM follows WHERE user_id = ?",
                        Long.class, userId);
        boolean followedOnly = !followedIds.isEmpty();

        LambdaQueryWrapper<Article> aw = new LambdaQueryWrapper<Article>()
                .eq(Article::getStatus, 1)
                .last("LIMIT 100");
        LambdaQueryWrapper<Video> vw = new LambdaQueryWrapper<Video>()
                .eq(Video::getStatus, 1)
                .last("LIMIT 100");
        if (followedOnly) {
            aw.in(Article::getAuthorId, followedIds).orderByDesc(Article::getCreatedAt);
            vw.in(Video::getAuthorId, followedIds).orderByDesc(Video::getCreatedAt);
        } else {
            aw.orderByDesc(Article::getViewCount).orderByDesc(Article::getLikeCount);
            vw.orderByDesc(Video::getViewCount).orderByDesc(Video::getLikeCount);
        }
        List<Article> articles = articleMapper.selectList(aw);
        List<Video> videos = videoMapper.selectList(vw);

        // 作者名批量填充
        List<Long> authorIds = new ArrayList<>();
        articles.forEach(a -> authorIds.add(a.getAuthorId()));
        videos.forEach(v -> authorIds.add(v.getAuthorId()));
        Map<Long, User> authors = new HashMap<>();
        List<Long> distinctIds = authorIds.stream().filter(Objects::nonNull).distinct()
                .collect(Collectors.toList());
        if (!distinctIds.isEmpty()) {
            authors = userMapper.selectBatchIds(distinctIds).stream()
                    .collect(Collectors.toMap(User::getId, u -> u));
        }

        List<Map<String, Object>> items = new ArrayList<>();
        for (Article a : articles) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("kind", "article");
            item.put("id", a.getId());
            item.put("title", a.getTitle());
            item.put("summary", a.getSummary());
            item.put("description", a.getSummary());
            item.put("coverImage", a.getCoverImage());
            item.put("coverGradient", null);
            item.put("authorId", a.getAuthorId());
            item.put("authorName", authorName(authors, a.getAuthorId()));
            item.put("viewCount", nz(a.getViewCount()));
            item.put("likeCount", nz(a.getLikeCount()));
            item.put("commentCount", nz(a.getCommentCount()));
            item.put("createdAt", a.getCreatedAt());
            item.put("categoryId", a.getCategoryId());
            items.add(item);
        }
        for (Video v : videos) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("kind", "video");
            item.put("id", v.getId());
            item.put("title", v.getTitle());
            item.put("summary", v.getDescription());
            item.put("description", v.getDescription());
            item.put("coverImage", null);
            item.put("coverGradient", v.getCoverGradient());
            item.put("authorId", v.getAuthorId());
            item.put("authorName", authorName(authors, v.getAuthorId()));
            item.put("viewCount", nz(v.getViewCount()));
            item.put("likeCount", nz(v.getLikeCount()));
            item.put("commentCount", nz(v.getCommentCount()));
            item.put("createdAt", v.getCreatedAt());
            item.put("categoryId", v.getCategoryId());
            item.put("isShort", v.getIsShort());
            item.put("duration", v.getDuration());
            items.add(item);
        }

        if (followedOnly) {
            items.sort(Comparator.comparing(
                    (Map<String, Object> m) -> (LocalDateTime) m.get("createdAt"),
                    Comparator.nullsLast(Comparator.naturalOrder())).reversed());
        } else {
            items.sort(Comparator.comparingInt((Map<String, Object> m) ->
                    (Integer) m.get("viewCount") + (Integer) m.get("likeCount") * 5).reversed());
        }

        int total = items.size();
        int from = Math.min(Math.max(0, (page - 1) * size), total);
        int to = Math.min(from + Math.max(1, size), total);
        Map<String, Object> body = new HashMap<>();
        body.put("success", true);
        body.put("data", items.subList(from, to));
        body.put("total", total);
        body.put("page", page);
        body.put("size", size);
        body.put("followedOnly", followedOnly);
        return ResponseEntity.ok(body);
    }

    private String authorName(Map<Long, User> authors, Long authorId) {
        User u = authorId == null ? null : authors.get(authorId);
        if (u == null) {
            return null;
        }
        return u.getNickname() != null ? u.getNickname() : u.getUsername();
    }

    private int nz(Integer v) {
        return v == null ? 0 : v;
    }
}
