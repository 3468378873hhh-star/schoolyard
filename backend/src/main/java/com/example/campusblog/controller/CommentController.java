package com.example.campusblog.controller;

import com.example.campusblog.entity.Article;
import com.example.campusblog.entity.Comment;
import com.example.campusblog.entity.User;
import com.example.campusblog.mapper.UserMapper;
import com.example.campusblog.service.ArticleService;
import com.example.campusblog.service.AuthService;
import com.example.campusblog.service.BehaviorService;
import com.example.campusblog.service.CommentService;
import com.example.campusblog.service.NotificationService;
import com.example.campusblog.util.HtmlSanitizer;
import com.example.campusblog.config.SchemaMigrator;
import com.example.campusblog.util.LocalCache;
import org.springframework.jdbc.core.JdbcTemplate;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/comment")
public class CommentController {

    private final CommentService commentService;
    private final ArticleService articleService;
    private final UserMapper userMapper;
    private final NotificationService notificationService;
    private final BehaviorService behaviorService;
    private final LocalCache localCache;
    private final AuthService authService;
    private final JdbcTemplate jdbcTemplate;
    private final SchemaMigrator schemaMigrator;

    public CommentController(CommentService commentService, ArticleService articleService,
                             UserMapper userMapper, NotificationService notificationService,
                             BehaviorService behaviorService, LocalCache localCache,
                             AuthService authService, JdbcTemplate jdbcTemplate,
                             SchemaMigrator schemaMigrator) {
        this.commentService = commentService;
        this.articleService = articleService;
        this.userMapper = userMapper;
        this.notificationService = notificationService;
        this.behaviorService = behaviorService;
        this.localCache = localCache;
        this.authService = authService;
        this.jdbcTemplate = jdbcTemplate;
        this.schemaMigrator = schemaMigrator;
    }

    @GetMapping("/article/{articleId}")
    public ResponseEntity<Map<String, Object>> listByArticleId(
            @PathVariable Long articleId,
            @RequestParam(defaultValue = "latest") String sort,
            HttpServletRequest request) {
        Map<String, Object> result = new HashMap<>();
        schemaMigrator.ensureCommentExtras();
        List<Comment> comments = commentService.findByArticleId(articleId);
        fillUsers(comments);
        fillLikeMeta(comments, authService.currentUserId(request));
        // 置顶恒在前；其余按 sort（latest 最新 / hot 点赞数+回复数），前端建树后顶级排序
        comments.sort((a, b) -> {
            int pa = a.getPinned() != null && a.getPinned() == 1 ? 1 : 0;
            int pb = b.getPinned() != null && b.getPinned() == 1 ? 1 : 0;
            if (pa != pb) return Integer.compare(pb, pa);
            if ("hot".equals(sort)) {
                int la = a.getLikeCount() == null ? 0 : a.getLikeCount();
                int lb = b.getLikeCount() == null ? 0 : b.getLikeCount();
                if (la != lb) return Integer.compare(lb, la);
            }
            java.time.LocalDateTime ta = a.getCreatedAt();
            java.time.LocalDateTime tb = b.getCreatedAt();
            if (ta == null || tb == null) return 0;
            return "hot".equals(sort) ? ta.compareTo(tb) : tb.compareTo(ta);
        });
        result.put("success", true);
        result.put("data", comments);
        return ResponseEntity.ok(result);
    }

    /** 评论点赞切换（v2.7.0）：登录态用户、唯一约束幂等，返回最新状态与计数 */
    @PostMapping("/{id}/like")
    public ResponseEntity<Map<String, Object>> toggleLike(@PathVariable Long id,
                                                          HttpServletRequest request) {
        Map<String, Object> result = new HashMap<>();
        User current = authService.currentUser(request);
        if (current == null) {
            result.put("success", false);
            result.put("message", "请先登录后再点赞");
            return ResponseEntity.ok(result);
        }
        if (commentService.getById(id) == null) {
            result.put("success", false);
            result.put("message", "评论不存在");
            return ResponseEntity.ok(result);
        }
        schemaMigrator.ensureCommentExtras();
        synchronized (("comment-like:" + current.getId() + ":" + id).intern()) {
            Integer exists = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM comment_likes WHERE user_id = ? AND comment_id = ?",
                    Integer.class, current.getId(), id);
            boolean liked;
            if (exists != null && exists > 0) {
                jdbcTemplate.update("DELETE FROM comment_likes WHERE user_id = ? AND comment_id = ?",
                        current.getId(), id);
                liked = false;
            } else {
                try {
                    jdbcTemplate.update(
                            "INSERT INTO comment_likes (user_id, comment_id) VALUES (?, ?)",
                            current.getId(), id);
                } catch (Exception duplicate) {
                    // 并发重复插入被唯一约束拦截：视为已点赞，幂等
                }
                liked = true;
            }
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM comment_likes WHERE comment_id = ?",
                    Integer.class, id);
            result.put("success", true);
            result.put("data", Map.of("id", id, "liked", liked,
                    "likeCount", count == null ? 0 : count));
        }
        return ResponseEntity.ok(result);
    }

    /** 评论置顶/取消置顶（v2.7.0）：仅文章作者本人或管理员 */
    @PostMapping("/{id}/pin")
    public ResponseEntity<Map<String, Object>> pin(@PathVariable Long id,
                                                   @RequestBody(required = false) Map<String, Object> body,
                                                   HttpServletRequest request) {
        Map<String, Object> result = new HashMap<>();
        Comment existing = commentService.getById(id);
        if (existing == null) {
            result.put("success", false);
            result.put("message", "评论不存在");
            return ResponseEntity.ok(result);
        }
        User current = authService.currentUser(request);
        if (current == null) {
            result.put("success", false);
            result.put("message", "请先登录后再操作");
            return ResponseEntity.ok(result);
        }
        Article article = articleService.getById(existing.getArticleId());
        Long authorId = article == null ? null : article.getAuthorId();
        if (!authService.isOwnerOrAdmin(current, authorId)) {
            result.put("success", false);
            result.put("message", "无权限：只有文章作者或管理员可置顶评论");
            return ResponseEntity.ok(result);
        }
        boolean pinned = body == null || !Boolean.FALSE.equals(body.get("pinned"));
        schemaMigrator.ensureCommentExtras();
        jdbcTemplate.update("UPDATE comments SET pinned = ? WHERE id = ?",
                pinned ? 1 : 0, id);
        result.put("success", true);
        result.put("data", Map.of("id", id, "pinned", pinned ? 1 : 0));
        return ResponseEntity.ok(result);
    }

    /** 批量填充置顶标记 / 点赞数 / 本人点赞状态（v2.7.0，三次 IN 查询） */
    private void fillLikeMeta(List<Comment> comments, Long currentUserId) {
        if (comments.isEmpty()) {
            return;
        }
        List<Long> ids = comments.stream().map(Comment::getId)
                .filter(Objects::nonNull).distinct().collect(Collectors.toList());
        String placeholders = String.join(",",
                java.util.Collections.nCopies(ids.size(), "?"));
        Map<Long, Integer> pinnedMap = new HashMap<>();
        Map<Long, Integer> likeMap = new HashMap<>();
        java.util.Set<Long> likedSet = new java.util.HashSet<>();
        try {
            jdbcTemplate.query("SELECT id, pinned FROM comments WHERE id IN ("
                            + placeholders + ")",
                    rs -> {
                        pinnedMap.put(rs.getLong("id"), rs.getInt("pinned"));
                    }, ids.toArray());
        } catch (Exception ignored) {
        }
        try {
            jdbcTemplate.query("SELECT comment_id, COUNT(*) AS cnt FROM comment_likes "
                            + "WHERE comment_id IN (" + placeholders + ") GROUP BY comment_id",
                    rs -> {
                        likeMap.put(rs.getLong("comment_id"), rs.getInt("cnt"));
                    }, ids.toArray());
        } catch (Exception ignored) {
        }
        if (currentUserId != null) {
            try {
                Object[] args = new Object[ids.size() + 1];
                args[0] = currentUserId;
                System.arraycopy(ids.toArray(), 0, args, 1, ids.size());
                jdbcTemplate.query("SELECT comment_id FROM comment_likes "
                                + "WHERE user_id = ? AND comment_id IN (" + placeholders + ")",
                        rs -> {
                            likedSet.add(rs.getLong("comment_id"));
                        }, args);
            } catch (Exception ignored) {
            }
        }
        for (Comment c : comments) {
            c.setPinned(pinnedMap.getOrDefault(c.getId(), 0));
            c.setLikeCount(likeMap.getOrDefault(c.getId(), 0));
            c.setLikedByMe(likedSet.contains(c.getId()));
        }
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> create(@RequestBody Comment comment,
                                                      HttpServletRequest request) {
        Map<String, Object> result = new HashMap<>();
        // 评论者取自登录态（v2.6.0）：忽略请求体 userId，防冒充他人评论
        User current = authService.currentUser(request);
        if (current == null) {
            result.put("success", false);
            result.put("message", "请先登录后再评论");
            return ResponseEntity.ok(result);
        }
        if (comment.getArticleId() == null
                || articleService.getById(comment.getArticleId()) == null) {
            result.put("success", false);
            result.put("message", "文章不存在");
            return ResponseEntity.ok(result);
        }
        comment.setId(null);
        comment.setUserId(current.getId());
        comment.setParentId(comment.getParentId() == null ? 0L : comment.getParentId());
        // 父评论必须属于同一篇文章，防跨文章挂载回复伪造通知
        if (comment.getParentId() > 0) {
            Comment parent = commentService.getById(comment.getParentId());
            if (parent == null || !comment.getArticleId().equals(parent.getArticleId())) {
                result.put("success", false);
                result.put("message", "被回复的评论不存在");
                return ResponseEntity.ok(result);
            }
        }
        // 空评论拦截（v3.1.0）：纯空格/纯标签内容不入库（此前可发表空评论）
        String plain = comment.getContent() == null ? ""
                : HtmlSanitizer.stripTags(comment.getContent()).trim();
        if (plain.isEmpty()) {
            result.put("success", false);
            result.put("message", "评论内容不能为空");
            return ResponseEntity.ok(result);
        }
        comment.setStatus(1);
        comment.setPinned(0);
        comment.setLikeCount(0);
        comment.setLikedByMe(false);
        // 评论纯文本入库（v2.5.0 防存储型 XSS，前端亦按文本渲染）
        comment.setContent(HtmlSanitizer.stripTags(comment.getContent()));

        boolean success = commentService.save(comment);
        result.put("success", success);
        result.put("message", success ? "评论成功" : "评论失败");
        if (success) {
            fillUsers(List.of(comment));
            result.put("data", comment);
            // 文章评论数 +1，并通知文章作者/被回复者（v2.0.0）
            articleService.incrementCommentCount(comment.getArticleId());
            // comment_count 会出现在热门文章缓存里，情感洞察亦随评论变化
            localCache.invalidate(LocalCache.NS_ARTICLE_HOT, LocalCache.NS_ARTICLE_LIST, LocalCache.NS_SMART);
            Article article = articleService.getById(comment.getArticleId());
            if (comment.getParentId() > 0) {
                Comment parent = commentService.getById(comment.getParentId());
                if (parent != null) {
                    notificationService.notify(parent.getUserId(), comment.getUserId(), "reply",
                            "有人回复了你的评论", comment.getContent(), "article",
                            comment.getArticleId(), comment.getId());
                }
            } else if (article != null) {
                notificationService.notify(article.getAuthorId(), comment.getUserId(), "comment",
                        "有人评论了你的文章", comment.getContent(), "article",
                        comment.getArticleId(), comment.getId());
            }
            behaviorService.record(comment.getUserId(), "comment", "article", comment.getArticleId());
        }
        return ResponseEntity.ok(result);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Object>> delete(@PathVariable Long id,
                                                      HttpServletRequest request) {
        Map<String, Object> result = new HashMap<>();
        Comment existing = commentService.getById(id);
        if (existing == null) {
            result.put("success", false);
            result.put("message", "评论不存在");
            return ResponseEntity.ok(result);
        }
        // 资源级权限（v2.6.0）：仅评论作者本人或管理员可删除
        User current = authService.currentUser(request);
        if (current == null) {
            result.put("success", false);
            result.put("message", "请先登录后再删除评论");
            return ResponseEntity.ok(result);
        }
        if (!authService.isOwnerOrAdmin(current, existing.getUserId())) {
            result.put("success", false);
            result.put("message", "无权限：只能删除自己的评论");
            return ResponseEntity.ok(result);
        }

        schemaMigrator.ensureCommentExtras();
        try {
            jdbcTemplate.update("DELETE FROM comment_likes WHERE comment_id = ?", id);
        } catch (Exception ignored) {
        }
        boolean success = commentService.removeById(id);
        if (success) {
            localCache.invalidate(LocalCache.NS_ARTICLE_HOT, LocalCache.NS_ARTICLE_LIST);
        }
        result.put("success", success);
        result.put("message", success ? "删除成功" : "删除失败");
        return ResponseEntity.ok(result);
    }

    /** 批量填充评论者昵称/头像（v2.0.0） */
    private void fillUsers(List<Comment> comments) {
        List<Long> userIds = comments.stream().map(Comment::getUserId)
                .filter(Objects::nonNull).distinct().collect(Collectors.toList());
        if (userIds.isEmpty()) {
            return;
        }
        Map<Long, User> users = userMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(User::getId, u -> u));
        for (Comment c : comments) {
            User u = users.get(c.getUserId());
            if (u != null) {
                c.setUserName(u.getNickname() != null ? u.getNickname() : u.getUsername());
                c.setUserAvatar(u.getAvatar());
            }
        }
    }
}
