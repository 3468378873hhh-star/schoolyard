package com.example.campusblog.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.campusblog.entity.Tag;
import com.example.campusblog.entity.User;
import com.example.campusblog.entity.Video;
import com.example.campusblog.entity.VideoComment;
import com.example.campusblog.mapper.FollowMapper;
import com.example.campusblog.mapper.TagMapper;
import com.example.campusblog.mapper.UserMapper;
import com.example.campusblog.mapper.VideoCommentMapper;
import com.example.campusblog.mapper.VideoMapper;
import com.example.campusblog.service.AuthService;
import com.example.campusblog.service.BehaviorService;
import com.example.campusblog.service.NotificationService;
import com.example.campusblog.service.SocialService;
import com.example.campusblog.service.VideoService;
import com.example.campusblog.service.VideoStreamService;
import com.example.campusblog.util.HtmlSanitizer;
import com.example.campusblog.util.LocalCache;
import com.example.campusblog.util.Responses;
import com.fasterxml.jackson.core.type.TypeReference;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 视频接口（v2.0.0 新增）：列表/详情/发布/点赞/收藏/分享/相关推荐/评论/作者频道视频。
 * v2.6.0 起写操作与个性化状态一律以登录态（Cookie 令牌）为准，
 * 请求体/参数中的 userId、authorId 不再采信，防冒充他人。
 */
@RestController
@RequestMapping("/api/video")
public class VideoController {

    private final VideoMapper videoMapper;
    private final VideoCommentMapper videoCommentMapper;
    private final TagMapper tagMapper;
    private final UserMapper userMapper;
    private final FollowMapper followMapper;
    private final VideoService videoService;
    private final VideoStreamService videoStreamService;
    private final SocialService socialService;
    private final NotificationService notificationService;
    private final BehaviorService behaviorService;
    private final JdbcTemplate jdbcTemplate;
    private final LocalCache localCache;
    private final AuthService authService;

    public VideoController(VideoMapper videoMapper, VideoCommentMapper videoCommentMapper,
                           TagMapper tagMapper, UserMapper userMapper, FollowMapper followMapper,
                           VideoService videoService, VideoStreamService videoStreamService,
                           SocialService socialService,
                           NotificationService notificationService, BehaviorService behaviorService,
                           JdbcTemplate jdbcTemplate, LocalCache localCache,
                           AuthService authService) {
        this.videoMapper = videoMapper;
        this.videoCommentMapper = videoCommentMapper;
        this.tagMapper = tagMapper;
        this.userMapper = userMapper;
        this.followMapper = followMapper;
        this.videoService = videoService;
        this.videoStreamService = videoStreamService;
        this.socialService = socialService;
        this.notificationService = notificationService;
        this.behaviorService = behaviorService;
        this.jdbcTemplate = jdbcTemplate;
        this.localCache = localCache;
        this.authService = authService;
    }

    /** 视频写操作后失效：热门列表 + 相关推荐（计数/排序都会变） */
    private void invalidateVideoCaches() {
        localCache.invalidate(LocalCache.NS_VIDEO_HOT, LocalCache.NS_VIDEO_RELATED,
                LocalCache.NS_SEARCH, LocalCache.NS_RECOMMEND);
    }

    @GetMapping("/list")
    public ResponseEntity<Map<String, Object>> list(
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String tag,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Boolean shortOnly,
            @RequestParam(defaultValue = "latest") String sort,
            @RequestParam(required = false) Long authorId,
            @RequestParam(required = false) Long userId,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "12") long size,
            HttpServletRequest request) {
        page = Math.max(1, Math.min(page, 10000));
        size = Math.max(1, Math.min(size, 50));
        final long fp = page, fs = size;
        // 点赞/收藏状态只按登录用户填充（v2.6.0），忽略参数 userId
        final Long effectiveUserId = authService.currentUserId(request);
        // 本地缓存 60s（v2.2.0）：仅「热门第一页 + 无 userId 个性化 + 无关键词/标签/作者过滤」
        // 的公共结果入缓存；带 userId 时含 liked/favorited，绝不缓存。
        // v2.5.0 扩展：latest/hot/likes 前 3 页公共结果均可缓存（写操作失效）
        boolean cacheable = ("hot".equals(sort) || "latest".equals(sort) || "likes".equals(sort))
                && page >= 1 && page <= 3 && effectiveUserId == null
                && authorId == null && size >= 1 && size <= 50
                && (keyword == null || keyword.isBlank())
                && (tag == null || tag.isBlank());
        if (cacheable) {
            String key = "sort=" + sort + "&cat=" + categoryId + "&short="
                    + Boolean.TRUE.equals(shortOnly) + "&page=" + page + "&size=" + size;
            Map<String, Object> cached = localCache.getOrLoad(LocalCache.NS_VIDEO_HOT, key, 120,
                    new TypeReference<Map<String, Object>>() {
                    }, () -> doList(categoryId, tag, keyword, shortOnly, sort, authorId, effectiveUserId, fp, fs));
            return ResponseEntity.ok(cached);
        }
        return ResponseEntity.ok(
                doList(categoryId, tag, keyword, shortOnly, sort, authorId, effectiveUserId, page, size));
    }

    private Map<String, Object> doList(Long categoryId, String tag, String keyword, Boolean shortOnly,
                                       String sort, Long authorId, Long userId, long page, long size) {
        LambdaQueryWrapper<Video> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Video::getStatus, 1)
                .eq(categoryId != null, Video::getCategoryId, categoryId)
                .eq(authorId != null, Video::getAuthorId, authorId)
                .eq(Boolean.TRUE.equals(shortOnly), Video::getIsShort, 1);
        if (keyword != null && !keyword.isBlank()) {
            wrapper.and(w -> w.like(Video::getTitle, keyword.trim())
                    .or().like(Video::getDescription, keyword.trim()));
        }
        if (tag != null && !tag.isBlank()) {
            List<Long> videoIds = jdbcTemplate.queryForList(
                    "SELECT vt.video_id FROM video_tags vt JOIN tags t ON t.id = vt.tag_id WHERE t.name = ?",
                    Long.class, tag.trim());
            if (videoIds.isEmpty()) {
                Map<String, Object> empty = new HashMap<>();
                empty.put("success", true);
                empty.put("data", List.of());
                empty.put("total", 0);
                empty.put("page", page);
                empty.put("size", size);
                empty.put("pages", 0);
                return empty;
            }
            wrapper.in(Video::getId, videoIds);
        }
        switch (sort == null ? "latest" : sort) {
            case "hot" -> wrapper.orderByDesc(Video::getViewCount).orderByDesc(Video::getLikeCount);
            case "likes" -> wrapper.orderByDesc(Video::getLikeCount).orderByDesc(Video::getViewCount);
            default -> wrapper.orderByDesc(Video::getCreatedAt);
        }
        IPage<Video> result = videoMapper.selectPage(new Page<>(page, size), wrapper);
        videoService.fillVideos(result.getRecords(), userId);
        Map<String, Object> body = new HashMap<>();
        body.put("success", true);
        body.put("data", result.getRecords());
        body.put("total", result.getTotal());
        body.put("page", result.getCurrent());
        body.put("size", result.getSize());
        body.put("pages", result.getPages());
        return body;
    }

    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> detail(@PathVariable Long id,
                                                      @RequestParam(required = false) Long userId,
                                                      HttpServletRequest request) {
        userId = authService.currentUserId(request);
        // 原子自增浏览量
        int updated = videoMapper.update(null, new LambdaUpdateWrapper<Video>()
                .eq(Video::getId, id)
                .setSql("view_count = COALESCE(view_count, 0) + 1"));
        if (updated == 0) {
            return Responses.fail("视频不存在");
        }
        Video video = videoMapper.selectById(id);
        videoService.fillVideos(List.of(video), userId);
        if (userId != null && video.getAuthorId() != null) {
            video.setSubscribed(followMapper.isFollowing(userId, video.getAuthorId()) > 0);
        }
        return Responses.ok(video);
    }


    /**
     * 视频流代理（v2.2.2）：mp4/webm 直链源站国内常无法直连，由后端拉取并同域转发。
     * 仅按 id 代理数据库中已存视频的 URL（防 SSRF，详见 VideoStreamService），
     * 转发 Range 支持拖动进度。B站/YouTube 嵌入视频不走此接口。
     */
    @RequestMapping(value = "/stream/{id}", method = {RequestMethod.GET, RequestMethod.HEAD})
    public void stream(@PathVariable Long id, HttpServletRequest request,
                       HttpServletResponse response) throws IOException {
        Video video = videoMapper.selectById(id);
        if (video == null || (video.getStatus() != null && video.getStatus() != 1)) {
            sendStreamError(response, 404, "视频不存在");
            return;
        }
        if (!videoStreamService.isProxyable(video)) {
            sendStreamError(response, 400, "该视频为嵌入播放，无需代理");
            return;
        }
        videoStreamService.proxy(video, request.getHeader("Range"), request.getHeader("If-Range"),
                "HEAD".equalsIgnoreCase(request.getMethod()),
                com.example.campusblog.service.LoginAttemptService.clientIp(request), response);
    }

    private void sendStreamError(HttpServletResponse response, int status, String message)
            throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"success\":false,\"message\":\"" + message + "\"}");
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> create(@RequestBody Map<String, Object> body,
                                                      HttpServletRequest request) {
        String title = Responses.stringValue(body, "title");
        String url = Responses.stringValue(body, "url");
        // 作者取自登录态（v2.6.0）：忽略请求体 authorId，防伪造作者发布
        User current = authService.currentUser(request);
        if (current == null) {
            return Responses.fail("请先登录后再发布视频");
        }
        Long authorId = current.getId();
        if (title == null || title.isBlank()) {
            return Responses.fail("视频标题不能为空");
        }
        VideoService.ParsedUrl parsed;
        try {
            parsed = videoService.parseUrl(url);
        } catch (IllegalArgumentException e) {
            return Responses.fail(e.getMessage());
        }
        // url 唯一：重复发布同一链接给出明确提示
        Long exist = videoMapper.selectCount(new LambdaQueryWrapper<Video>().eq(Video::getUrl, url.trim()));
        if (exist != null && exist > 0) {
            return Responses.fail("该视频链接已发布过，请勿重复发布");
        }
        Video video = new Video();
        video.setTitle(HtmlSanitizer.stripTags(title.trim()));
        String description = Responses.stringValue(body, "description");
        video.setDescription(description == null ? null : HtmlSanitizer.stripTags(description));
        video.setUrl(url.trim());
        video.setEmbedUrl(parsed.embedUrl());
        video.setSourceType(parsed.sourceType());
        video.setCategoryId(Responses.longValue(body, "categoryId"));
        video.setAuthorId(authorId);
        video.setDuration(Responses.stringValue(body, "duration"));
        Object isShort = body.get("isShort");
        video.setIsShort(isShort instanceof Number n ? n.intValue()
                : (Boolean.TRUE.equals(isShort) ? 1 : 0));
        String gradient = Responses.stringValue(body, "coverGradient");
        video.setCoverGradient(gradient == null || gradient.isBlank()
                ? "linear-gradient(135deg, #667eea 0%, #764ba2 100%)" : gradient);
        video.setViewCount(0);
        video.setLikeCount(0);
        video.setFavoriteCount(0);
        video.setCommentCount(0);
        video.setShareCount(0);
        video.setStatus(1);
        videoMapper.insert(video);

        // 标签：不存在则创建并关联
        Object tagsObj = body.get("tags");
        if (tagsObj instanceof List<?> tagList) {
            for (Object t : tagList) {
                if (t == null || t.toString().isBlank()) {
                    continue;
                }
                String name = t.toString().trim();
                Tag tag = tagMapper.findByName(name);
                if (tag == null) {
                    tag = new Tag(name, "#409EFF");
                    tagMapper.insert(tag);
                }
                jdbcTemplate.update("INSERT IGNORE INTO video_tags (video_id, tag_id) VALUES (?, ?)",
                        video.getId(), tag.getId());
            }
        }
        invalidateVideoCaches();
        localCache.invalidate(LocalCache.NS_TAG, LocalCache.NS_TAG_CLOUD);
        videoService.fillVideos(List.of(video), authorId);
        // 通知关注者：你关注的作者发布了新视频
        notificationService.notifyFollowers(authorId, "关注的作者发布了新视频",
                video.getTitle(), "video", video.getId());
        behaviorService.record(authorId, "publish", "video", video.getId());
        return Responses.ok("发布成功", video);
    }

    /**
     * 删除视频（v3.1.0）：作者本人或管理员可删；关联评论/点赞/收藏/标签/
     * 通知一并清理，本站上传的本地文件同步删除。此前无删除接口，
     * 测试视频只能改库清理。
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Object>> delete(@PathVariable Long id,
                                                      HttpServletRequest request) {
        User current = authService.currentUser(request);
        if (current == null) {
            return Responses.fail("请先登录后再删除视频");
        }
        Video video = videoMapper.selectById(id);
        if (video == null) {
            return Responses.fail("视频不存在");
        }
        if (!authService.isOwnerOrAdmin(current, video.getAuthorId())) {
            return Responses.fail("无权限：只能删除自己的视频");
        }
        for (String sql : new String[]{
                "DELETE FROM video_comments WHERE video_id = ?",
                "DELETE FROM video_likes WHERE video_id = ?",
                "DELETE FROM video_favorites WHERE video_id = ?",
                "DELETE FROM video_tags WHERE video_id = ?",
                "DELETE FROM notifications WHERE target_type = 'video' AND target_id = ?"}) {
            try {
                jdbcTemplate.update(sql, id);
            } catch (Exception ignored) {
            }
        }
        videoMapper.deleteById(id);
        // 本站上传文件同步删除（路径穿越防护：只删 uploads 目录内文件）
        String url = video.getUrl();
        if (url != null && url.startsWith("/uploads/")) {
            try {
                java.nio.file.Path base = java.nio.file.Paths.get("./uploads")
                        .toAbsolutePath().normalize();
                java.nio.file.Path file = base.resolve(url.substring("/uploads/".length()))
                        .normalize();
                if (file.startsWith(base)) {
                    java.nio.file.Files.deleteIfExists(file);
                }
            } catch (Exception ignored) {
            }
        }
        invalidateVideoCaches();
        return Responses.ok("删除成功", Map.of("id", id));
    }

    @PostMapping("/{id}/like")
    public ResponseEntity<Map<String, Object>> like(@PathVariable Long id,
                                                    @RequestBody(required = false) Map<String, Object> body,
                                                    HttpServletRequest request) {
        Video video = videoMapper.selectById(id);
        if (video == null) {
            return Responses.fail("视频不存在");
        }
        // 点赞用户取自登录态（v2.6.0）；旧版匿名 +1 已移除，防刷计数
        User current = authService.currentUser(request);
        if (current == null) {
            return Responses.fail("请先登录后再点赞");
        }
        Long userId = current.getId();
        boolean liked = socialService.toggle("video_likes", "video_id", userId, id);
        videoMapper.update(null, new LambdaUpdateWrapper<Video>()
                .eq(Video::getId, id)
                .setSql(liked ? "like_count = COALESCE(like_count, 0) + 1"
                        : "like_count = GREATEST(COALESCE(like_count, 0) - 1, 0)"));
        invalidateVideoCaches();
        Video fresh = videoMapper.selectById(id);
        if (liked) {
            notificationService.notify(video.getAuthorId(), userId, "like",
                    "有人点赞了你的视频", video.getTitle(), "video", id);
            behaviorService.record(userId, "like", "video", id);
        }
        return Responses.ok(Map.of("liked", liked,
                "likeCount", fresh.getLikeCount() == null ? 0 : fresh.getLikeCount()));
    }

    @PostMapping("/{id}/favorite")
    public ResponseEntity<Map<String, Object>> favorite(@PathVariable Long id,
                                                        @RequestBody(required = false) Map<String, Object> body,
                                                        HttpServletRequest request) {
        Video video = videoMapper.selectById(id);
        if (video == null) {
            return Responses.fail("视频不存在");
        }
        User current = authService.currentUser(request);
        if (current == null) {
            return Responses.fail("请先登录后再收藏");
        }
        Long userId = current.getId();
        boolean favorited = socialService.toggle("video_favorites", "video_id", userId, id);
        videoMapper.update(null, new LambdaUpdateWrapper<Video>()
                .eq(Video::getId, id)
                .setSql(favorited ? "favorite_count = COALESCE(favorite_count, 0) + 1"
                        : "favorite_count = GREATEST(COALESCE(favorite_count, 0) - 1, 0)"));
        invalidateVideoCaches();
        Video fresh = videoMapper.selectById(id);
        if (favorited) {
            notificationService.notify(video.getAuthorId(), userId, "favorite",
                    "有人收藏了你的视频", video.getTitle(), "video", id);
            behaviorService.record(userId, "favorite", "video", id);
        }
        return Responses.ok(Map.of("favorited", favorited,
                "favoriteCount", fresh.getFavoriteCount() == null ? 0 : fresh.getFavoriteCount()));
    }

    @PostMapping("/{id}/share")
    public ResponseEntity<Map<String, Object>> share(@PathVariable Long id,
                                                     @RequestBody(required = false) Map<String, Object> body,
                                                     HttpServletRequest request) {
        int updated = videoMapper.update(null, new LambdaUpdateWrapper<Video>()
                .eq(Video::getId, id)
                .setSql("share_count = COALESCE(share_count, 0) + 1"));
        if (updated == 0) {
            return Responses.fail("视频不存在");
        }
        invalidateVideoCaches();
        Video fresh = videoMapper.selectById(id);
        // 分享计数允许游客（有限流），行为只记登录用户本人（v2.6.0）
        behaviorService.record(authService.currentUserId(request), "share", "video", id);
        return Responses.ok(Map.of("shareCount",
                fresh.getShareCount() == null ? 0 : fresh.getShareCount()));
    }

    @GetMapping("/{id}/related")
    public ResponseEntity<Map<String, Object>> related(@PathVariable Long id,
                                                       @RequestParam(defaultValue = "6") int limit) {
        // 本地缓存 60s（v2.2.0）：相关推荐无 userId 个性化状态；视频不存在返回 null 不入缓存
        int lim = Math.max(1, Math.min(limit, 20));
        List<Video> related = localCache.getOrLoad(LocalCache.NS_VIDEO_RELATED,
                "id=" + id + "&limit=" + lim, 60,
                new TypeReference<List<Video>>() {
                }, () -> loadRelated(id, lim));
        if (related == null) {
            return Responses.fail("视频不存在");
        }
        return Responses.ok(related);
    }

    /** @return 相关视频列表；视频不存在时返回 null（LocalCache 不缓存 null） */
    private List<Video> loadRelated(Long id, int lim) {
        Video video = videoMapper.selectById(id);
        if (video == null) {
            return null;
        }
        Set<Long> pickedIds = new LinkedHashSet<>();
        List<Video> related = new ArrayList<>();
        // 同分类优先
        if (video.getCategoryId() != null) {
            List<Video> sameCategory = videoMapper.selectList(new LambdaQueryWrapper<Video>()
                    .eq(Video::getStatus, 1)
                    .eq(Video::getCategoryId, video.getCategoryId())
                    .ne(Video::getId, id)
                    .orderByDesc(Video::getViewCount)
                    .last("LIMIT " + lim));
            for (Video v : sameCategory) {
                if (pickedIds.add(v.getId())) {
                    related.add(v);
                }
            }
        }
        // 同标签补充
        if (related.size() < lim) {
            List<Long> tagVideoIds = jdbcTemplate.queryForList(
                    "SELECT DISTINCT vt2.video_id FROM video_tags vt1 "
                            + "JOIN video_tags vt2 ON vt2.tag_id = vt1.tag_id "
                            + "WHERE vt1.video_id = ? AND vt2.video_id <> ?",
                    Long.class, id, id);
            tagVideoIds.removeAll(pickedIds);
            if (!tagVideoIds.isEmpty()) {
                List<Video> sameTag = videoMapper.selectList(new LambdaQueryWrapper<Video>()
                        .eq(Video::getStatus, 1)
                        .in(Video::getId, tagVideoIds)
                        .orderByDesc(Video::getViewCount)
                        .last("LIMIT " + (lim - related.size())));
                for (Video v : sameTag) {
                    if (pickedIds.add(v.getId())) {
                        related.add(v);
                    }
                }
            }
        }
        // 不足补热门
        if (related.size() < lim) {
            LambdaQueryWrapper<Video> hot = new LambdaQueryWrapper<Video>()
                    .eq(Video::getStatus, 1)
                    .ne(Video::getId, id)
                    .orderByDesc(Video::getViewCount)
                    .orderByDesc(Video::getLikeCount)
                    .last("LIMIT " + (lim - related.size()));
            if (!pickedIds.isEmpty()) {
                hot.notIn(Video::getId, pickedIds);
            }
            related.addAll(videoMapper.selectList(hot));
        }
        videoService.fillVideos(related, null);
        return related;
    }

    @GetMapping("/{id}/comments")
    public ResponseEntity<Map<String, Object>> comments(@PathVariable Long id) {
        List<VideoComment> comments = videoCommentMapper.selectList(new LambdaQueryWrapper<VideoComment>()
                .eq(VideoComment::getVideoId, id)
                .eq(VideoComment::getStatus, 1)
                .orderByAsc(VideoComment::getCreatedAt));
        fillCommentUsers(comments);
        return Responses.ok(comments);
    }

    @PostMapping("/{id}/comments")
    public ResponseEntity<Map<String, Object>> createComment(@PathVariable Long id,
                                                             @RequestBody Map<String, Object> body,
                                                             HttpServletRequest request) {
        Video video = videoMapper.selectById(id);
        if (video == null) {
            return Responses.fail("视频不存在");
        }
        // 评论者取自登录态（v2.6.0），忽略请求体 userId
        User current = authService.currentUser(request);
        if (current == null) {
            return Responses.fail("请先登录后再评论");
        }
        Long userId = current.getId();
        String content = Responses.stringValue(body, "content");
        if (content == null || content.isBlank()) {
            return Responses.fail("评论内容不能为空");
        }
        Long parentId = Responses.longValue(body, "parentId");
        if (parentId != null && parentId > 0) {
            VideoComment parent = videoCommentMapper.selectById(parentId);
            if (parent == null || !id.equals(parent.getVideoId())) {
                return Responses.fail("被回复的评论不存在");
            }
        }
        VideoComment comment = new VideoComment();
        comment.setVideoId(id);
        comment.setUserId(userId);
        comment.setContent(HtmlSanitizer.stripTags(content.trim()));
        comment.setParentId(parentId == null ? 0L : parentId);
        comment.setStatus(1);
        videoCommentMapper.insert(comment);
        videoMapper.update(null, new LambdaUpdateWrapper<Video>()
                .eq(Video::getId, id)
                .setSql("comment_count = COALESCE(comment_count, 0) + 1"));
        invalidateVideoCaches();

        // 通知：回复通知被回复者，顶级评论通知视频作者
        if (comment.getParentId() > 0) {
            VideoComment parent = videoCommentMapper.selectById(comment.getParentId());
            if (parent != null) {
                notificationService.notify(parent.getUserId(), userId, "reply",
                        "有人回复了你的评论", comment.getContent(), "video", id);
            }
        } else {
            notificationService.notify(video.getAuthorId(), userId, "comment",
                    "有人评论了你的视频", comment.getContent(), "video", id);
        }
        behaviorService.record(userId, "comment", "video", id);
        fillCommentUsers(List.of(comment));
        return Responses.ok("评论成功", comment);
    }

    @DeleteMapping("/comment/{commentId}")
    public ResponseEntity<Map<String, Object>> deleteComment(@PathVariable Long commentId,
                                                             HttpServletRequest request) {
        VideoComment comment = videoCommentMapper.selectById(commentId);
        if (comment == null) {
            return Responses.fail("评论不存在");
        }
        // 资源级权限（v2.6.0）：仅评论作者本人或管理员可删除
        User current = authService.currentUser(request);
        if (current == null) {
            return Responses.fail("请先登录后再删除评论");
        }
        if (!authService.isOwnerOrAdmin(current, comment.getUserId())) {
            return Responses.fail("无权限：只能删除自己的评论");
        }
        videoCommentMapper.deleteById(commentId);
        videoMapper.update(null, new LambdaUpdateWrapper<Video>()
                .eq(Video::getId, comment.getVideoId())
                .setSql("comment_count = GREATEST(COALESCE(comment_count, 0) - 1, 0)"));
        invalidateVideoCaches();
        return Responses.ok("删除成功", null);
    }

    @GetMapping("/author/{authorId}")
    public ResponseEntity<Map<String, Object>> authorVideos(@PathVariable Long authorId,
                                                            @RequestParam(required = false) Long userId,
                                                            HttpServletRequest request) {
        userId = authService.currentUserId(request);
        List<Video> videos = videoMapper.selectList(new LambdaQueryWrapper<Video>()
                .eq(Video::getStatus, 1)
                .eq(Video::getAuthorId, authorId)
                .orderByDesc(Video::getCreatedAt));
        videoService.fillVideos(videos, userId);
        return Responses.ok(videos);
    }

    private void fillCommentUsers(List<VideoComment> comments) {
        List<Long> userIds = comments.stream().map(VideoComment::getUserId)
                .filter(Objects::nonNull).distinct().collect(Collectors.toList());
        if (userIds.isEmpty()) {
            return;
        }
        Map<Long, com.example.campusblog.entity.User> users = userMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(com.example.campusblog.entity.User::getId, u -> u));
        for (VideoComment c : comments) {
            com.example.campusblog.entity.User u = users.get(c.getUserId());
            if (u != null) {
                c.setUserName(u.getNickname() != null ? u.getNickname() : u.getUsername());
                c.setUserAvatar(u.getAvatar());
            }
        }
    }
}
