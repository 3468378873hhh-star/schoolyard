package com.example.campusblog.service;

import com.example.campusblog.entity.User;
import com.example.campusblog.entity.Video;
import com.example.campusblog.config.SchemaMigrator;
import com.example.campusblog.mapper.UserMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 视频相关服务（v2.0.0）：批量填充作者/标签/点赞收藏状态，以及发布时解析视频链接。
 */
@Service
public class VideoService {

    private final UserMapper userMapper;
    private final JdbcTemplate jdbcTemplate;
    private final SocialService socialService;
    private final SchemaMigrator schemaMigrator;

    public VideoService(UserMapper userMapper, JdbcTemplate jdbcTemplate, SocialService socialService,
                        SchemaMigrator schemaMigrator) {
        this.userMapper = userMapper;
        this.jdbcTemplate = jdbcTemplate;
        this.socialService = socialService;
        this.schemaMigrator = schemaMigrator;
    }

    /** 解析结果：嵌入播放地址 + 来源类型 */
    public record ParsedUrl(String embedUrl, String sourceType) {
    }

    private static final Pattern BILIBILI_BV = Pattern.compile("bilibili\\.com/video/(BV[0-9A-Za-z]+)");
    private static final Pattern YOUTUBE_WATCH = Pattern.compile("youtube\\.com/watch\\?[^#]*v=([0-9A-Za-z_-]{6,})");
    private static final Pattern YOUTUBE_SHORT = Pattern.compile("youtu\\.be/([0-9A-Za-z_-]{6,})");
    private static final Pattern YOUTUBE_SHORTS = Pattern.compile("youtube\\.com/shorts/([0-9A-Za-z_-]{6,})");
    private static final Pattern DIRECT_FILE = Pattern.compile("(?i)\\.(mp4|webm|mov)(\\?.*)?$");
    // v3.0.7 本地上传视频：本站 /uploads/<uuid>.(mp4|webm|mov) 同源直连播放
    private static final Pattern LOCAL_UPLOAD = Pattern.compile(
            "(?i)^/uploads/[0-9a-f-]{36}\\.(mp4|webm|mov)$");

    /**
     * 解析用户提交的视频链接，生成嵌入播放地址。
     * 支持：B站完整链接（BV 号）、YouTube watch/youtu.be/shorts、mp4/webm 直链。
     * 不支持的链接抛 IllegalArgumentException，message 可直接返回前端。
     */
    public ParsedUrl parseUrl(String url) {
        if (url == null || url.isBlank()) {
            throw new IllegalArgumentException("视频链接不能为空");
        }
        String u = url.trim();
        if (u.length() > 700) {
            throw new IllegalArgumentException("视频链接过长（上限 700 字符）");
        }
        Matcher local = LOCAL_UPLOAD.matcher(u);
        if (local.matches()) {
            return new ParsedUrl(u, "webm".equalsIgnoreCase(local.group(1)) ? "webm" : "mp4");
        }
        if (!u.startsWith("http://") && !u.startsWith("https://")) {
            throw new IllegalArgumentException("视频链接必须是 http(s) 开头的完整链接，或先上传本地视频");
        }
        if (u.contains("b23.tv")) {
            throw new IllegalArgumentException("暂不支持 b23.tv 短链，请打开视频后复制 bilibili.com 的完整链接再发布");
        }
        Matcher m = BILIBILI_BV.matcher(u);
        if (m.find()) {
            return new ParsedUrl("//player.bilibili.com/player.html?bvid=" + m.group(1) + "&autoplay=0", "bilibili");
        }
        m = YOUTUBE_WATCH.matcher(u);
        if (m.find()) {
            return new ParsedUrl("https://www.youtube.com/embed/" + m.group(1), "youtube");
        }
        m = YOUTUBE_SHORT.matcher(u);
        if (m.find()) {
            return new ParsedUrl("https://www.youtube.com/embed/" + m.group(1), "youtube");
        }
        m = YOUTUBE_SHORTS.matcher(u);
        if (m.find()) {
            return new ParsedUrl("https://www.youtube.com/embed/" + m.group(1), "youtube");
        }
        if (DIRECT_FILE.matcher(u).find()) {
            return new ParsedUrl(u, "mp4");
        }
        throw new IllegalArgumentException("暂不支持该视频链接，请使用 B站完整链接、YouTube 链接或 mp4/webm/mov 直链");
    }

    /** 批量填充作者、标签；userId 非空时填充 liked/favorited */
    public void fillVideos(Collection<Video> videos, Long userId) {
        if (videos == null || videos.isEmpty()) {
            return;
        }
        // 作者
        List<Long> authorIds = videos.stream().map(Video::getAuthorId)
                .filter(Objects::nonNull).distinct().collect(Collectors.toList());
        Map<Long, User> authors = new HashMap<>();
        if (!authorIds.isEmpty()) {
            authors = userMapper.selectBatchIds(authorIds).stream()
                    .collect(Collectors.toMap(User::getId, Function.identity()));
        }
        // 标签
        List<Long> videoIds = videos.stream().map(Video::getId)
                .filter(Objects::nonNull).collect(Collectors.toList());
        Map<Long, List<String>> tagMap = new HashMap<>();
        if (!videoIds.isEmpty()) {
            String placeholders = videoIds.stream().map(id -> "?").collect(Collectors.joining(","));
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                    "SELECT vt.video_id AS video_id, t.name AS name FROM video_tags vt "
                            + "JOIN tags t ON t.id = vt.tag_id WHERE vt.video_id IN (" + placeholders + ")",
                    videoIds.toArray());
            for (Map<String, Object> row : rows) {
                Long vid = ((Number) row.get("video_id")).longValue();
                tagMap.computeIfAbsent(vid, k -> new ArrayList<>()).add(String.valueOf(row.get("name")));
            }
        }
        // 封面图（v3.0.1，cover_image 列原生 SQL 读，迁移未完成时静默跳过）
        schemaMigrator.ensureVideoCover();
        Map<Long, String> coverMap = new HashMap<>();
        if (!videoIds.isEmpty()) {
            try {
                String placeholders = videoIds.stream().map(id -> "?").collect(Collectors.joining(","));
                for (Map<String, Object> row : jdbcTemplate.queryForList(
                        "SELECT id, cover_image FROM videos WHERE id IN (" + placeholders + ")",
                        videoIds.toArray())) {
                    if (row.get("cover_image") != null) {
                        coverMap.put(((Number) row.get("id")).longValue(),
                                String.valueOf(row.get("cover_image")));
                    }
                }
            } catch (Exception ignored) {
                // 列尚未建好时前端按 url 映射兜底
            }
        }
        // 点赞/收藏状态
        Set<Long> likedIds = userId == null ? Set.of()
                : socialService.targetIdsOfUser("video_likes", "video_id", userId);
        Set<Long> favoritedIds = userId == null ? Set.of()
                : socialService.targetIdsOfUser("video_favorites", "video_id", userId);

        for (Video v : videos) {
            User author = authors.get(v.getAuthorId());
            if (author != null) {
                v.setAuthorName(author.getNickname() != null ? author.getNickname() : author.getUsername());
                v.setAuthorAvatar(author.getAvatar());
            }
            v.setTags(tagMap.getOrDefault(v.getId(), new ArrayList<>()));
            v.setCoverImage(coverMap.get(v.getId()));
            v.setLiked(likedIds.contains(v.getId()));
            v.setFavorited(favoritedIds.contains(v.getId()));
        }
    }
}
