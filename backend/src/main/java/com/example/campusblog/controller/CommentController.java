package com.example.campusblog.controller;

import com.example.campusblog.entity.Article;
import com.example.campusblog.entity.Comment;
import com.example.campusblog.entity.User;
import com.example.campusblog.mapper.UserMapper;
import com.example.campusblog.service.ArticleService;
import com.example.campusblog.service.BehaviorService;
import com.example.campusblog.service.CommentService;
import com.example.campusblog.service.NotificationService;
import com.example.campusblog.util.HtmlSanitizer;
import com.example.campusblog.util.LocalCache;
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

    public CommentController(CommentService commentService, ArticleService articleService,
                             UserMapper userMapper, NotificationService notificationService,
                             BehaviorService behaviorService, LocalCache localCache) {
        this.commentService = commentService;
        this.articleService = articleService;
        this.userMapper = userMapper;
        this.notificationService = notificationService;
        this.behaviorService = behaviorService;
        this.localCache = localCache;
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
    public ResponseEntity<Map<String, Object>> create(@RequestBody Comment comment) {
        Map<String, Object> result = new HashMap<>();
        comment.setParentId(comment.getParentId() == null ? 0L : comment.getParentId());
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
    public ResponseEntity<Map<String, Object>> delete(@PathVariable Long id) {
        Map<String, Object> result = new HashMap<>();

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
