package com.example.campusblog.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.campusblog.entity.Article;
import com.example.campusblog.entity.User;
import com.example.campusblog.entity.Video;
import com.example.campusblog.mapper.ArticleMapper;
import com.example.campusblog.mapper.FollowMapper;
import com.example.campusblog.mapper.UserMapper;
import com.example.campusblog.mapper.VideoMapper;
import com.example.campusblog.service.ArticleService;
import com.example.campusblog.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import com.example.campusblog.service.VideoService;
import com.example.campusblog.util.Responses;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 频道与收藏列表（v2.0.0 新增）：
 * GET /api/channel/{userId}、GET /api/user/{id}/favorites、GET /api/user/{id}/favorite-videos
 */
@RestController
public class ChannelController {

    private final UserMapper userMapper;
    private final ArticleMapper articleMapper;
    private final VideoMapper videoMapper;
    private final FollowMapper followMapper;
    private final ArticleService articleService;
    private final VideoService videoService;
    private final JdbcTemplate jdbcTemplate;
    private final AuthService authService;

    public ChannelController(UserMapper userMapper, ArticleMapper articleMapper,
                             VideoMapper videoMapper, FollowMapper followMapper,
                             ArticleService articleService, VideoService videoService,
                             JdbcTemplate jdbcTemplate, AuthService authService) {
        this.userMapper = userMapper;
        this.articleMapper = articleMapper;
        this.videoMapper = videoMapper;
        this.followMapper = followMapper;
        this.articleService = articleService;
        this.videoService = videoService;
        this.jdbcTemplate = jdbcTemplate;
        this.authService = authService;
    }

    /** 收藏列表是「我的收藏」私有数据（v2.6.0）：仅本人或管理员可看 */
    private boolean canViewFavorites(Long id, HttpServletRequest request) {
        return authService.isOwnerOrAdmin(authService.currentUser(request), id);
    }

    @GetMapping("/api/channel/{userId}")
    public ResponseEntity<Map<String, Object>> channel(@PathVariable Long userId,
                                                       @RequestParam(required = false) Long viewerId,
                                                       HttpServletRequest request) {
        // 订阅状态按登录用户判断（v2.6.0），频道本身为公开资料
        viewerId = authService.currentUserId(request);
        User user = userMapper.selectById(userId);
        if (user == null) {
            return Responses.fail("用户不存在");
        }
        Map<String, Object> userInfo = new LinkedHashMap<>();
        userInfo.put("id", user.getId());
        userInfo.put("username", user.getUsername());
        userInfo.put("nickname", user.getNickname());
        userInfo.put("avatar", user.getAvatar());
        userInfo.put("role", user.getRole());
        userInfo.put("createdAt", user.getCreatedAt());

        Long articleCount = articleMapper.selectCount(new LambdaQueryWrapper<Article>()
                .eq(Article::getAuthorId, userId).eq(Article::getStatus, 1));
        Long videoCount = videoMapper.selectCount(new LambdaQueryWrapper<Video>()
                .eq(Video::getAuthorId, userId).eq(Video::getStatus, 1));

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("user", userInfo);
        data.put("followers", followMapper.countFollowers(userId));
        data.put("followings", followMapper.countFollowings(userId));
        data.put("articleCount", articleCount == null ? 0 : articleCount);
        data.put("videoCount", videoCount == null ? 0 : videoCount);
        data.put("subscribed", viewerId != null && followMapper.isFollowing(viewerId, userId) > 0);
        return Responses.ok(data);
    }

    /** 用户收藏的文章列表（填充作者） */
    @GetMapping("/api/user/{id}/favorites")
    public ResponseEntity<Map<String, Object>> favoriteArticles(@PathVariable Long id,
                                                                HttpServletRequest request) {
        if (!canViewFavorites(id, request)) {
            return Responses.fail("无权限：收藏列表仅本人可见，请先登录");
        }
        List<Long> articleIds = jdbcTemplate.queryForList(
                "SELECT article_id FROM article_favorites WHERE user_id = ? ORDER BY created_at DESC",
                Long.class, id);
        if (articleIds.isEmpty()) {
            return Responses.ok(List.of());
        }
        List<Article> articles = articleMapper.selectList(new LambdaQueryWrapper<Article>()
                .in(Article::getId, articleIds)
                .eq(Article::getStatus, 1));
        // 按收藏时间顺序排列
        articles.sort((a, b) -> Integer.compare(articleIds.indexOf(a.getId()), articleIds.indexOf(b.getId())));
        articleService.fillAuthorInfo(articles);
        return Responses.ok(articles);
    }

    /** 用户收藏的视频列表（填充作者/标签/状态） */
    @GetMapping("/api/user/{id}/favorite-videos")
    public ResponseEntity<Map<String, Object>> favoriteVideos(@PathVariable Long id,
                                                              HttpServletRequest request) {
        if (!canViewFavorites(id, request)) {
            return Responses.fail("无权限：收藏列表仅本人可见，请先登录");
        }
        List<Long> videoIds = jdbcTemplate.queryForList(
                "SELECT video_id FROM video_favorites WHERE user_id = ? ORDER BY created_at DESC",
                Long.class, id);
        if (videoIds.isEmpty()) {
            return Responses.ok(List.of());
        }
        List<Video> videos = videoMapper.selectList(new LambdaQueryWrapper<Video>()
                .in(Video::getId, videoIds)
                .eq(Video::getStatus, 1));
        videos.sort((a, b) -> Integer.compare(videoIds.indexOf(a.getId()), videoIds.indexOf(b.getId())));
        videoService.fillVideos(videos, id);
        return Responses.ok(videos);
    }
}
