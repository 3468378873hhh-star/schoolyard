package com.example.campusblog.service;

import com.example.campusblog.entity.User;
import com.example.campusblog.entity.Video;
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

    public VideoService(UserMapper userMapper, JdbcTemplate jdbcTemplate, SocialService socialService) {
        this.userMapper = userMapper;
        this.jdbcTemplate = jdbcTemplate;
        this.socialService = socialService;
    }

    /** 解析结果：嵌入播放地址 + 来源类型 */
    public record ParsedUrl(String embedUrl, String sourceType) {
    }

    private static final Pattern BILIBILI_BV = Pattern.compile("bilibili\\.com/video/(BV[0-9A-Za-z]+)");
    private static final Pattern YOUTUBE_WATCH = Pattern.compile("youtube\\.com/watch\\?[^#]*v=([0-9A-Za-z_-]{6,})");
    private static final Pattern YOUTUBE_SHORT = Pattern.compile("youtu\\.be/([0-9A-Za-z_-]{6,})");
    private static final Pattern YOUTUBE_SHORTS = Pattern.compile("youtube\\.com/shorts/([0-9A-Za-z_-]{6,})");
    private static final Pattern DIRECT_FILE = Pattern.compile("(?i)\\.(mp4|webm)(\\?.*)?$");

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
        if (u.length() > 1000) {
            throw new IllegalArgumentException("视频链接过长（上限 1000 字符）");
        }
        if (!u.startsWith("http://") && !u.startsWith("https://")) {
            throw new IllegalArgumentException("视频链接必须是 http(s) 开头的完整链接");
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
        throw new IllegalArgumentException("暂不支持该视频链接，请使用 B站完整链接、YouTube 链接或 mp4/webm 直链");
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
            v.setLiked(likedIds.contains(v.getId()));
            v.setFavorited(favoritedIds.contains(v.getId()));
        }
    }
}
