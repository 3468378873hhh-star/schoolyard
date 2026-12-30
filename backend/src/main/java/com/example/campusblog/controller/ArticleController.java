package com.example.campusblog.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.campusblog.entity.Article;
import com.example.campusblog.entity.User;
import com.example.campusblog.service.ArticleService;
import com.example.campusblog.service.AuthService;
import com.example.campusblog.service.BehaviorService;
import com.example.campusblog.service.NotificationService;
import com.example.campusblog.service.SocialService;
import com.example.campusblog.util.HtmlSanitizer;
import com.example.campusblog.util.LocalCache;
import com.example.campusblog.util.Responses;
import com.fasterxml.jackson.core.type.TypeReference;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/article")
public class ArticleController {

    private final ArticleService articleService;
    private final SocialService socialService;
    private final NotificationService notificationService;
    private final BehaviorService behaviorService;
    private final LocalCache localCache;
    private final SearchController searchController;
    private final AuthService authService;

    public ArticleController(ArticleService articleService, SocialService socialService,
                             NotificationService notificationService, BehaviorService behaviorService,
                             LocalCache localCache, SearchController searchController,
                             AuthService authService) {
        this.articleService = articleService;
        this.socialService = socialService;
        this.notificationService = notificationService;
        this.behaviorService = behaviorService;
        this.localCache = localCache;
        this.searchController = searchController;
        this.authService = authService;
    }

    /** 文章写操作后失效相关公共缓存 */
    private void invalidateArticleCaches() {
        localCache.invalidate(LocalCache.NS_ARTICLE_HOT, LocalCache.NS_ARTICLE_LIST,
                LocalCache.NS_SEARCH, LocalCache.NS_RECOMMEND, LocalCache.NS_SMART);
    }

    /** 分页参数钳制（v3.1.0）：page>=1，size 1..50，防 size=10000 全量拉取 */
    static long clampPage(long page) { return Math.max(1, Math.min(page, 10000)); }
    static long clampSize(long size) { return Math.max(1, Math.min(size, 50)); }

    /** 入库前净化（v2.5.0 存储型 XSS）：正文白名单、标题/摘要纯文本、封面 URL 协议校验 */
    private void sanitizeArticle(Article article) {
        if (article.getTitle() != null) {
            article.setTitle(HtmlSanitizer.stripTags(article.getTitle()));
        }
        if (article.getSummary() != null) {
            article.setSummary(HtmlSanitizer.stripTags(article.getSummary()));
        }
        if (article.getContent() != null) {
            article.setContent(HtmlSanitizer.sanitize(article.getContent()));
        }
        String cover = article.getCoverImage();
        if (cover != null && !cover.isBlank()
                && !cover.trim().startsWith("/") && !cover.trim().startsWith("http://")
                && !cover.trim().startsWith("https://")) {
            article.setCoverImage(null);
        }
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> list(
            @RequestParam(required = false) Long categoryId,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) Boolean full) {
        page = clampPage(page);
        size = clampSize(size);
        // 列表默认不返回正文减负（v2.5.0）；后台编辑传 full=1 取正文
        if (Boolean.TRUE.equals(full)) {
            return ResponseEntity.ok(pageBody(
                    articleService.pageArticlesFull(categoryId, page, size)));
        }
        // 公共列表缓存 120s（v3.1.0 性能）：无个性化字段，写操作整命名空间失效；
        // 此前每次列表 6 次远程 DB 往返（分页+计数+标签+收藏+字数+作者）约 2.5s
        final long p = page, s = size;
        Map<String, Object> cached = localCache.getOrLoad(LocalCache.NS_ARTICLE_LIST,
                "cat=" + categoryId + "&page=" + p + "&size=" + s, 120,
                new TypeReference<Map<String, Object>>() {
                }, () -> pageBody(articleService.pageArticles(categoryId, p, s)));
        return ResponseEntity.ok(cached);
    }

    private Map<String, Object> pageBody(IPage<Article> result) {
        Map<String, Object> body = new HashMap<>();
        body.put("success", true);
        body.put("data", result.getRecords());
        body.put("total", result.getTotal());
        body.put("page", result.getCurrent());
        body.put("size", result.getSize());
        body.put("pages", result.getPages());
        return body;
    }

    @GetMapping("/hot")
    public ResponseEntity<Map<String, Object>> hot(
            @RequestParam(defaultValue = "5") int limit) {
        // 本地缓存 60s（v2.2.0）：无 userId 个性化状态，可安全共享
        int clamped = Math.max(1, Math.min(limit, 20));
        List<Article> hot = localCache.getOrLoad(LocalCache.NS_ARTICLE_HOT, "limit=" + clamped, 60,
                new TypeReference<List<Article>>() {
                }, () -> articleService.hotArticles(clamped));
        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("data", hot);
        return ResponseEntity.ok(result);
    }

    /**
     * 点赞切换（v2.6.0）：必须登录，用户 id 取自登录态，忽略请求体 userId
     * （防冒充他人点赞/刷计数）；旧版无 userId 的匿名 +1 已移除。
     */
    @PostMapping("/{id}/like")
    public ResponseEntity<Map<String, Object>> like(@PathVariable Long id,
                                                    @RequestBody(required = false) Map<String, Object> body,
                                                    HttpServletRequest request) {
        User current = authService.currentUser(request);
        if (current == null) {
            return Responses.fail("请先登录后再点赞");
        }
        Long userId = current.getId();
        Article article = articleService.getById(id);
        if (article == null) {
            return Responses.fail("文章不存在");
        }
        boolean liked = socialService.toggle("article_likes", "article_id", userId, id);
        int likeCount = articleService.adjustLikeCount(id, liked ? 1 : -1);
        localCache.invalidate(LocalCache.NS_ARTICLE_HOT, LocalCache.NS_ARTICLE_LIST);
        if (liked) {
            notificationService.notify(article.getAuthorId(), userId, "like",
                    "有人点赞了你的文章", article.getTitle(), "article", id);
            behaviorService.record(userId, "like", "article", id);
        }
        return Responses.ok(Map.of("id", id, "liked", liked, "likeCount", likeCount));
    }

    /** 收藏切换（v2.0.0）：通知作者，favoriteCount 查表计数 */
    @PostMapping("/{id}/favorite")
    public ResponseEntity<Map<String, Object>> favorite(@PathVariable Long id,
                                                        @RequestBody(required = false) Map<String, Object> body,
                                                        HttpServletRequest request) {
        // 收藏用户取自登录态（v2.6.0），忽略请求体 userId
        User current = authService.currentUser(request);
        if (current == null) {
            return Responses.fail("请先登录后再收藏");
        }
        Long userId = current.getId();
        Article article = articleService.getById(id);
        if (article == null) {
            return Responses.fail("文章不存在");
        }
        boolean favorited = socialService.toggle("article_favorites", "article_id", userId, id);
        if (favorited) {
            notificationService.notify(article.getAuthorId(), userId, "favorite",
                    "有人收藏了你的文章", article.getTitle(), "article", id);
            behaviorService.record(userId, "favorite", "article", id);
        }
        int favoriteCount = socialService.countByTarget("article_favorites", "article_id", id);
        return Responses.ok(Map.of("id", id, "favorited", favorited, "favoriteCount", favoriteCount));
    }

    /** 当前用户对文章的点赞/收藏状态（v2.0.0） */
    @GetMapping("/{id}/state")
    public ResponseEntity<Map<String, Object>> state(@PathVariable Long id,
                                                     @RequestParam(required = false) Long userId,
                                                     HttpServletRequest request) {
        // 点赞/收藏状态只查登录用户本人（v2.6.0），不按参数查他人状态
        userId = authService.currentUserId(request);
        if (userId == null) {
            return Responses.ok(Map.of("liked", false, "favorited", false));
        }
        boolean liked = socialService.exists("article_likes", "article_id", userId, id);
        boolean favorited = socialService.exists("article_favorites", "article_id", userId, id);
        return Responses.ok(Map.of("liked", liked, "favorited", favorited));
    }

    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> getById(@PathVariable Long id,
                                                       @RequestParam(required = false) Long userId,
                                                       HttpServletRequest request) {
        // 浏览行为只记登录用户本人（v2.6.0），防伪造他人行为污染推荐画像
        userId = authService.currentUserId(request);
        Map<String, Object> result = new HashMap<>();
        Article article = articleService.findByIdWithView(id);

        if (article != null) {
            // 记录浏览行为（v2.1.0）：供推荐画像与已读降权使用，旁路不影响详情
            if (userId != null) {
                behaviorService.record(userId, "view", "article", id);
            }
            result.put("success", true);
            result.put("data", article);
        } else {
            result.put("success", false);
            result.put("message", "文章不存在");
        }

        return ResponseEntity.ok(result);
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> create(@RequestBody Article article,
                                                      HttpServletRequest request) {
        Map<String, Object> result = new HashMap<>();
        // 作者取自登录态（v2.6.0）：忽略请求体 authorId，防伪造作者发文
        User current = authService.currentUser(request);
        if (current == null) {
            result.put("success", false);
            result.put("message", "请先登录后再发布文章");
            return ResponseEntity.ok(result);
        }
        article.setId(null);
        article.setAuthorId(current.getId());
        sanitizeArticle(article);
        if (article.getStatus() == null) {
            article.setStatus(1);
        }
        article.setViewCount(0);
        article.setLikeCount(0);
        article.setCommentCount(0);

        boolean success = articleService.save(article);
        if (success) {
            invalidateArticleCaches();
        }
        result.put("success", success);
        result.put("message", success ? "创建成功" : "创建失败");
        if (success) {
            result.put("data", article);
            // 通知关注者：你关注的作者发布了新文章（v2.0.0）
            if (article.getAuthorId() != null) {
                notificationService.notifyFollowers(article.getAuthorId(),
                        "关注的作者发布了新文章", article.getTitle(), "article", article.getId());
                behaviorService.record(article.getAuthorId(), "publish", "article", article.getId());
            }
        }
        return ResponseEntity.ok(result);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Map<String, Object>> update(@PathVariable Long id, @RequestBody Article article,
                                                      HttpServletRequest request) {
        Map<String, Object> result = new HashMap<>();
        Article existing = articleService.getById(id);
        if (existing == null) {
            result.put("success", false);
            result.put("message", "文章不存在");
            return ResponseEntity.ok(result);
        }
        // 资源级权限（v2.6.0）：仅作者本人或管理员可修改，防改 URL 越权改他人文章
        User current = authService.currentUser(request);
        if (current == null) {
            result.put("success", false);
            result.put("message", "请先登录后再修改文章");
            return ResponseEntity.ok(result);
        }
        if (!authService.isOwnerOrAdmin(current, existing.getAuthorId())) {
            result.put("success", false);
            result.put("message", "无权限：只能修改自己的文章");
            return ResponseEntity.ok(result);
        }
        sanitizeArticle(article);
        // 只允许改可编辑字段：作者与计数（浏览/点赞/评论）保持原值，防请求体篡改
        existing.setTitle(article.getTitle());
        existing.setContent(article.getContent());
        existing.setSummary(article.getSummary());
        existing.setCategoryId(article.getCategoryId());
        existing.setCoverImage(article.getCoverImage());
        if (article.getStatus() != null) {
            existing.setStatus(article.getStatus());
        }

        boolean success = articleService.updateById(existing);
        if (success) {
            invalidateArticleCaches();
        }
        result.put("success", success);
        result.put("message", success ? "更新成功" : "更新失败");
        return ResponseEntity.ok(result);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Object>> delete(@PathVariable Long id,
                                                      HttpServletRequest request) {
        Map<String, Object> result = new HashMap<>();
        Article existing = articleService.getById(id);
        if (existing == null) {
            result.put("success", false);
            result.put("message", "文章不存在");
            return ResponseEntity.ok(result);
        }
        // 资源级权限（v2.6.0）：仅作者本人或管理员可删除
        User current = authService.currentUser(request);
        if (current == null) {
            result.put("success", false);
            result.put("message", "请先登录后再删除文章");
            return ResponseEntity.ok(result);
        }
        if (!authService.isOwnerOrAdmin(current, existing.getAuthorId())) {
            result.put("success", false);
            result.put("message", "无权限：只能删除自己的文章");
            return ResponseEntity.ok(result);
        }

        boolean success = articleService.removeById(id);
        if (success) {
            invalidateArticleCaches();
        }
        result.put("success", success);
        result.put("message", success ? "删除成功" : "删除失败");
        return ResponseEntity.ok(result);
    }

    /**
     * 旧版文章搜索（兼容保留，v2.5.0 统一走搜索中心逻辑）：
     * 支持 BM25 相关性与拼音匹配，返回结构与旧版一致 {success, data:[文章]}，另附 total。
     */
    @GetMapping("/search")
    public ResponseEntity<Map<String, Object>> search(@RequestParam String keyword,
                                                      HttpServletRequest request) {
        ResponseEntity<Map<String, Object>> unified = searchController.search(
                keyword, null, null, "relevance", "article", null, 1, 50, request);
        Map<String, Object> body = unified.getBody();
        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        if (body != null && body.get("data") instanceof Map<?, ?> data) {
            result.put("data", data.get("articles"));
            result.put("total", data.get("articleTotal"));
        } else {
            result.put("data", List.of());
            result.put("total", 0);
        }
        return ResponseEntity.ok(result);
    }
}
