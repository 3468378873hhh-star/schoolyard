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
import com.example.campusblog.util.LocalCache;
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

    public CommentController(CommentService commentService, ArticleService articleService,
                             UserMapper userMapper, NotificationService notificationService,
                             BehaviorService behaviorService, LocalCache localCache,
                             AuthService authService) {
        this.commentService = commentService;
        this.articleService = articleService;
        this.userMapper = userMapper;
        this.notificationService = notificationService;
        this.behaviorService = behaviorService;
        this.localCache = localCache;
        this.authService = authService;
    }

    @GetMapping("/article/{articleId}")
    public ResponseEntity<Map<String, Object>> listByArticleId(@PathVariable Long articleId) {
        Map<String, Object> result = new HashMap<>();
        List<Comment> comments = commentService.findByArticleId(articleId);
        fillUsers(comments);
        result.put("success", true);
        result.put("data", comments);
        return ResponseEntity.ok(result);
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
        comment.setStatus(1);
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
            localCache.invalidate(LocalCache.NS_ARTICLE_HOT, LocalCache.NS_SMART);
            Article article = articleService.getById(comment.getArticleId());
            if (comment.getParentId() > 0) {
                Comment parent = commentService.getById(comment.getParentId());
                if (parent != null) {
                    notificationService.notify(parent.getUserId(), comment.getUserId(), "reply",
                            "有人回复了你的评论", comment.getContent(), "article", comment.getArticleId());
                }
            } else if (article != null) {
                notificationService.notify(article.getAuthorId(), comment.getUserId(), "comment",
                        "有人评论了你的文章", comment.getContent(), "article", comment.getArticleId());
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

        boolean success = commentService.removeById(id);
        if (success) {
            localCache.invalidate(LocalCache.NS_ARTICLE_HOT);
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
