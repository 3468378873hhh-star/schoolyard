package com.example.campusblog.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.campusblog.entity.Article;
import com.example.campusblog.entity.Video;
import com.example.campusblog.mapper.ArticleMapper;
import com.example.campusblog.mapper.VideoMapper;
import com.example.campusblog.service.ArticleService;
import com.example.campusblog.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import com.example.campusblog.service.BehaviorService;
import com.example.campusblog.service.VideoService;
import com.example.campusblog.util.LocalCache;
import com.example.campusblog.util.Pinyin;
import com.fasterxml.jackson.core.type.TypeReference;
import com.example.campusblog.util.Responses;
import com.example.campusblog.util.TextTokens;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 搜索中心（v2.1.0 算法升级）：文章+视频统一搜索。
 *  - 相关性：BM25（k1=1.2, b=0.75），文档 = 标题（词频 x3）+ 摘要/简介（x2）
 *    + 标签（x2）+ 正文（x1）；分词为中文 2-gram + 英文单词，多关键词求和。
 *  - 拼音：纯字母关键词额外做拼音首字母/全拼片段匹配标题与标签
 *    （如 xy=校园、xx=学习、xiao=校…），命中加分并可单独召回。
 *  - sort=latest/hot/likes 保持原有排序（过滤条件同相关性）。
 * 返回结构与 v2.0.0 一致：data{articles,videos,total}，文章/视频另附 score。
 */
@RestController
@RequestMapping("/api/search")
public class SearchController {

    private static final double BM25_K1 = 1.2;
    private static final double BM25_B = 0.75;
    /** 拼音命中标题/标签的加分（与 BM25 分数量级对齐） */
    private static final double PINYIN_TITLE_BONUS = 2.0;
    private static final double PINYIN_TAG_BONUS = 1.5;

    private final ArticleMapper articleMapper;
    private final VideoMapper videoMapper;
    private final ArticleService articleService;
    private final VideoService videoService;
    private final BehaviorService behaviorService;
    private final JdbcTemplate jdbcTemplate;
    private final LocalCache localCache;
    private final AuthService authService;

    public SearchController(ArticleMapper articleMapper, VideoMapper videoMapper,
                            ArticleService articleService, VideoService videoService,
                            BehaviorService behaviorService, JdbcTemplate jdbcTemplate,
                            LocalCache localCache, AuthService authService) {
        this.articleMapper = articleMapper;
        this.videoMapper = videoMapper;
        this.articleService = articleService;
        this.videoService = videoService;
        this.behaviorService = behaviorService;
        this.jdbcTemplate = jdbcTemplate;
        this.localCache = localCache;
        this.authService = authService;
    }

    /** 一篇待打分文档：加权词频 + 文档长度（加权词数）+ 拼音匹配文本 */
    private record Doc(Map<String, Double> tf, double length,
                       String title, List<String> tags, String rawText) {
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
            @RequestParam(defaultValue = "10") int size,
            HttpServletRequest request) {
        // 个性化状态与搜索行为只认登录态（v2.6.0），忽略参数 userId 防伪造他人行为
        userId = authService.currentUserId(request);
        page = Math.max(1, Math.min(page, 10000));
        size = Math.max(1, Math.min(size, 50));
        final int fp = page, fs = size;
        // 公共结果缓存 45s（v2.5.0）：无 userId 个性化时命中缓存，避免全量 BM25 重算；
        // 搜索日志/行为仍每次记录。文章/视频写操作会失效 NS_SEARCH。
        if (userId == null) {
            String key = "kw=" + (keyword == null ? "" : keyword.trim().toLowerCase())
                    + "&cat=" + categoryId + "&tag=" + tagId + "&sort=" + sort
                    + "&type=" + type + "&page=" + page + "&size=" + size;
            Map<String, Object> cached = localCache.getOrLoad(LocalCache.NS_SEARCH, key, 120,
                    new TypeReference<Map<String, Object>>() {
                    }, () -> doSearch(keyword, categoryId, tagId, sort, type, null, fp, fs));
            recordSearch(keyword, null);
            return ResponseEntity.ok(cached);
        }
        return ResponseEntity.ok(
                doSearch(keyword, categoryId, tagId, sort, type, userId, page, size));
    }

    private void recordSearch(String keyword, Long userId) {
        if (keyword == null || keyword.isBlank()) {
            return;
        }
        try {
            jdbcTemplate.update("INSERT INTO search_logs (keyword, user_id) VALUES (?, ?)",
                    keyword.trim().length() > 200 ? keyword.trim().substring(0, 200) : keyword.trim(),
                    userId);
        } catch (Exception ignored) {
        }
        behaviorService.record(userId, "search", null, null, keyword.trim());
    }

    private Map<String, Object> doSearch(String keyword, Long categoryId, Long tagId,
                                         String sort, String type, Long userId,
                                         int page, int size) {
        List<String> words = splitWords(keyword);
        // 查询词项：每个关键词分词（中文 2-gram + 英文单词）后去重
        Set<String> queryTerms = new LinkedHashSet<>();
        for (String w : words) {
            queryTerms.addAll(TextTokens.tokenize(w, null));
        }

        if (userId != null) {
            recordSearch(keyword, userId);
        }

        List<Article> articles = new ArrayList<>();
        List<Video> videos = new ArrayList<>();
        if (!"video".equals(type)) {
            // 只取打分/卡片所需列，正文截断 3000 字（v3.1.0 性能：此前全表全正文拉取）
            QueryWrapper<Article> aw = new QueryWrapper<Article>()
                    .select("id", "title", "summary", "LEFT(content, 3000) AS content",
                            "category_id", "author_id", "cover_image", "view_count",
                            "like_count", "comment_count", "status", "created_at", "updated_at")
                    .eq("status", 1)
                    .eq(categoryId != null, "category_id", categoryId)
                    .orderByDesc("view_count").last("LIMIT 300");
            if (tagId != null) {
                List<Long> ids = jdbcTemplate.queryForList(
                        "SELECT article_id FROM article_tags WHERE tag_id = ?", Long.class, tagId);
                if (ids.isEmpty()) {
                    aw.eq("id", -1L);
                } else {
                    aw.in("id", ids);
                }
            }
            articles = articleMapper.selectList(aw);
        }
        if (!"article".equals(type)) {
            LambdaQueryWrapper<Video> vw = new LambdaQueryWrapper<Video>()
                    .eq(Video::getStatus, 1)
                    .eq(categoryId != null, Video::getCategoryId, categoryId)
                    .orderByDesc(Video::getViewCount).last("LIMIT 300");
            if (tagId != null) {
                List<Long> ids = jdbcTemplate.queryForList(
                        "SELECT video_id FROM video_tags WHERE tag_id = ?", Long.class, tagId);
                if (ids.isEmpty()) {
                    vw.eq(Video::getId, -1L);
                } else {
                    vw.in(Video::getId, ids);
                }
            }
            videos = videoMapper.selectList(vw);
        }

        // 构建文档并统一计算 IDF（文章+视频同一语料）
        Map<Long, List<String>> articleTags = loadTags("article_tags", "article_id",
                articles.stream().map(Article::getId).collect(Collectors.toList()));
        Map<Long, List<String>> videoTags = loadTags("video_tags", "video_id",
                videos.stream().map(Video::getId).collect(Collectors.toList()));
        Map<Long, Doc> articleDocs = new HashMap<>();
        for (Article a : articles) {
            articleDocs.put(a.getId(), buildDoc(a.getTitle(), a.getSummary(),
                    TextTokens.stripHtml(a.getContent()),
                    articleTags.getOrDefault(a.getId(), List.of())));
        }
        Map<Long, Doc> videoDocs = new HashMap<>();
        for (Video v : videos) {
            videoDocs.put(v.getId(), buildDoc(v.getTitle(), v.getDescription(), null,
                    videoTags.getOrDefault(v.getId(), List.of())));
        }
        List<Doc> corpus = new ArrayList<>();
        corpus.addAll(articleDocs.values());
        corpus.addAll(videoDocs.values());
        Map<String, Double> idf = computeIdf(corpus, queryTerms);
        double avgdl = corpus.isEmpty() ? 1
                : corpus.stream().mapToDouble(Doc::length).average().orElse(1);

        // 打分过滤：BM25 > 0 或拼音命中或原文子串命中（单字/短语兜底）
        Map<Long, Double> articleScores = new HashMap<>();
        articles = articles.stream().filter(a -> {
            double s = relevance(words, queryTerms, articleDocs.get(a.getId()), idf, avgdl);
            articleScores.put(a.getId(), s);
            return words.isEmpty() || s > 0;
        }).collect(Collectors.toList());
        Map<Long, Double> videoScores = new HashMap<>();
        videos = videos.stream().filter(v -> {
            double s = relevance(words, queryTerms, videoDocs.get(v.getId()), idf, avgdl);
            videoScores.put(v.getId(), s);
            return words.isEmpty() || s > 0;
        }).collect(Collectors.toList());
        articles.forEach(a -> a.setScore(round4(articleScores.getOrDefault(a.getId(), 0.0))));
        videos.forEach(v -> v.setScore(round4(videoScores.getOrDefault(v.getId(), 0.0))));

        sortArticles(articles, articleScores, sort);
        sortVideos(videos, videoScores, sort);

        int articleTotal = articles.size();
        int videoTotal = videos.size();
        int total = articleTotal + videoTotal;
        List<Article> pageArticles = slice(articles, page, size);
        List<Video> pageVideos = slice(videos, page, size);
        // 列表卡片不需要正文，响应中去掉以减小体积（v2.5.0）
        pageArticles.forEach(a -> a.setContent(null));
        articleService.fillAuthorInfo(pageArticles);
        videoService.fillVideos(pageVideos, userId);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("articles", pageArticles);
        data.put("videos", pageVideos);
        // 命令面板分组（v2.7.0）：标签/用户同源真实查询（名称子串或拼音命中），不暴露邮箱
        data.put("tags", searchTags(words));
        data.put("users", searchUsers(words));
        data.put("total", total);
        // 分组总数（v2.5.0）：前端分组标题用真实总数，避免与总计差数
        data.put("articleTotal", articleTotal);
        data.put("videoTotal", videoTotal);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", true);
        body.put("data", data);
        body.put("total", total);
        body.put("page", page);
        body.put("size", size);
        return body;
    }

    /** 标签分组：全部标签（≤200）在内存做子串/拼音匹配，最多 5 条 */
    private List<Map<String, Object>> searchTags(List<String> words) {
        if (words.isEmpty()) {
            return List.of();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        try {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                    "SELECT id, name FROM tags WHERE status = 1 ORDER BY id LIMIT 200");
            for (Map<String, Object> row : rows) {
                Object nameObj = row.get("name") != null ? row.get("name") : row.get("NAME");
                Object idObj = row.get("id") != null ? row.get("id") : row.get("ID");
                if (nameObj == null || idObj == null) continue;
                String name = String.valueOf(nameObj);
                if (matchesWords(words, name)) {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("id", ((Number) idObj).longValue());
                    item.put("name", name);
                    result.add(item);
                    if (result.size() >= 5) break;
                }
            }
        } catch (Exception ignored) {
        }
        return result;
    }

    /** 用户分组：昵称/用户名子串或拼音匹配，最多 5 条，只回 id/昵称/用户名/头像 */
    private List<Map<String, Object>> searchUsers(List<String> words) {
        if (words.isEmpty()) {
            return List.of();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        try {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                    "SELECT id, username, nickname, avatar FROM users "
                            + "WHERE status = 1 ORDER BY id LIMIT 200");
            for (Map<String, Object> row : rows) {
                String nickname = str(row, "nickname");
                String username = str(row, "username");
                String display = nickname != null && !nickname.isBlank() ? nickname : username;
                if (display == null || !(matchesWords(words, display)
                        || (username != null && matchesWords(words, username)))) {
                    continue;
                }
                Object idObj = row.get("id") != null ? row.get("id") : row.get("ID");
                if (idObj == null) continue;
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("id", ((Number) idObj).longValue());
                item.put("nickname", display);
                item.put("username", username);
                item.put("avatar", str(row, "avatar"));
                result.add(item);
                if (result.size() >= 5) break;
            }
        } catch (Exception ignored) {
        }
        return result;
    }

    private String str(Map<String, Object> row, String key) {
        Object v = row.get(key) != null ? row.get(key) : row.get(key.toUpperCase());
        return v == null ? null : String.valueOf(v);
    }

    private boolean matchesWords(List<String> words, String text) {
        String lower = text.toLowerCase();
        for (String word : words) {
            String w = word.toLowerCase();
            if (lower.contains(w)) return true;
            if (Pinyin.isPinyinQuery(word) && Pinyin.matchScore(word, text) > 0) return true;
        }
        return false;
    }

    /** 搜索建议：匹配文章/视频标题与标签名（支持拼音首字母/全拼），最多 8 条 */
    @GetMapping("/suggest")
    public ResponseEntity<Map<String, Object>> suggest(@RequestParam(required = false) String q) {
        if (q == null || q.isBlank()) {
            return Responses.ok(List.of());
        }
        String query = q.trim();
        String like = "%" + query + "%";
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
        if (Pinyin.isPinyinQuery(query) && suggestions.size() < 8) {
            // 拼音首字母/全拼匹配：取热门标题与全部标签在内存匹配
            List<String> candidates = new ArrayList<>();
            candidates.addAll(jdbcTemplate.queryForList(
                    "SELECT title FROM articles WHERE status = 1 ORDER BY view_count DESC LIMIT 200",
                    String.class));
            candidates.addAll(jdbcTemplate.queryForList(
                    "SELECT title FROM videos WHERE status = 1 ORDER BY view_count DESC LIMIT 200",
                    String.class));
            candidates.addAll(jdbcTemplate.queryForList(
                    "SELECT name FROM tags WHERE status = 1 LIMIT 200", String.class));
            for (String candidate : candidates) {
                if (suggestions.size() >= 8) {
                    break;
                }
                if (Pinyin.matchScore(query, candidate) > 0) {
                    suggestions.add(candidate);
                }
            }
        }
        return Responses.ok(suggestions.stream().limit(8).collect(Collectors.toList()));
    }

    /**
     * 热门搜索：近 30 天 search_logs 聚合，无数据时给默认词。
     * 本地缓存 60s（v2.2.0）：搜索写入不主动失效，靠 TTL 自然刷新，避免缓存被写穿。
     */
    @GetMapping("/hot")
    public ResponseEntity<Map<String, Object>> hot() {
        List<Map<String, Object>> data = localCache.getOrLoad(LocalCache.NS_SEARCH_HOT, "all", 60,
                new TypeReference<List<Map<String, Object>>>() {
                }, this::loadHotKeywords);
        return Responses.ok(data);
    }

    private List<Map<String, Object>> loadHotKeywords() {
        java.sql.Timestamp since = java.sql.Timestamp.valueOf(
                java.time.LocalDateTime.now().minusDays(30));
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT keyword, COUNT(*) AS count FROM search_logs "
                        + "WHERE created_at >= ? "
                        + "GROUP BY keyword ORDER BY count DESC LIMIT 10", since);
        List<Map<String, Object>> data = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            Object keyword = row.get("keyword") != null ? row.get("keyword") : row.get("KEYWORD");
            Object count = row.get("count") != null ? row.get("count") : row.get("COUNT");
            item.put("keyword", keyword);
            item.put("count", ((Number) count).longValue());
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
        return data;
    }

    // ---- BM25 ----

    private Doc buildDoc(String title, String summary, String content, List<String> tags) {
        Map<String, Double> tf = new HashMap<>();
        TextTokens.addTermFreq(tf, title, 3.0, null);      // 标题词频 x3
        TextTokens.addTermFreq(tf, summary, 2.0, null);    // 摘要/简介 x2
        for (String tag : tags) {
            TextTokens.addTermFreq(tf, tag, 2.0, null);    // 标签 x2
        }
        TextTokens.addTermFreq(tf, content, 1.0, null);    // 正文 x1
        double length = tf.values().stream().mapToDouble(Double::doubleValue).sum();
        String rawText = ((title == null ? "" : title) + " "
                + (summary == null ? "" : summary) + " "
                + String.join(" ", tags) + " "
                + (content == null ? "" : content)).toLowerCase();
        return new Doc(tf, Math.max(1, length), title == null ? "" : title, tags, rawText);
    }

    /** IDF = ln(1 + (N - df + 0.5) / (df + 0.5))，恒为正，避免负分 */
    private Map<String, Double> computeIdf(List<Doc> corpus, Set<String> queryTerms) {
        Map<String, Double> idf = new HashMap<>();
        int n = corpus.size();
        for (String term : queryTerms) {
            long df = corpus.stream().filter(d -> d.tf().containsKey(term)).count();
            idf.put(term, Math.log(1 + (n - df + 0.5) / (df + 0.5)));
        }
        return idf;
    }

    /**
     * 相关性总分 = BM25 + 拼音加分；原文子串命中但 BM25 为 0 时给兜底分
     * （如单字查询、2-gram 切不开的短语），保证召回不低于旧版子串搜索。
     */
    private double relevance(List<String> words, Set<String> queryTerms, Doc doc,
                             Map<String, Double> idf, double avgdl) {
        if (words.isEmpty() || doc == null) {
            return 0;
        }
        double score = 0;
        int matchedTerms = 0;
        for (String term : queryTerms) {
            double tf = doc.tf().getOrDefault(term, 0.0);
            if (tf <= 0) {
                continue;
            }
            matchedTerms++;
            double norm = 1 - BM25_B + BM25_B * doc.length() / Math.max(1, avgdl);
            score += idf.getOrDefault(term, 0.0) * tf * (BM25_K1 + 1) / (tf + BM25_K1 * norm);
        }
        // 覆盖率惩罚（v2.5.0）：多词查询只命中少数 2-gram 的弱相关文档降权，
        // 避免仅靠单个常见词（如「生活」）排到强相关结果前面
        if (!queryTerms.isEmpty() && matchedTerms > 0) {
            double coverage = (double) matchedTerms / queryTerms.size();
            score *= 0.35 + 0.65 * coverage;
        }
        // 无关结果过滤（v3.1.0）：长查询只命中个别常见 2-gram（如「不存在的词组」
        // 命中「的」「测试」）且无短语/拼音命中时判为不相关，避免无结果时返回无关文章
        if (queryTerms.size() >= 4 && matchedTerms > 0
                && (double) matchedTerms / queryTerms.size() < 0.34) {
            boolean phraseHit = words.stream().anyMatch(w -> w.length() >= 2
                    && doc.rawText().contains(w.toLowerCase()));
            boolean pinyinHit = words.stream().anyMatch(w -> Pinyin.isPinyinQuery(w)
                    && Pinyin.matchScore(w, doc.title()) > 0);
            if (!phraseHit && !pinyinHit) {
                return 0;
            }
        }
        // 短语精确命中加分：标题 > 标签 > 原文
        for (String word : words) {
            String w = word.toLowerCase();
            if (w.length() < 2) {
                continue;
            }
            if (doc.title().toLowerCase().contains(w)) {
                score += 3.0;
            } else if (doc.tags().stream().anyMatch(t -> t.toLowerCase().contains(w))) {
                score += 2.0;
            } else if (doc.rawText().contains(w)) {
                score += 0.8;
            }
        }
        for (String word : words) {
            if (Pinyin.isPinyinQuery(word)) {
                score += Pinyin.matchScore(word, doc.title()) * PINYIN_TITLE_BONUS;
                double bestTag = 0;
                for (String tag : doc.tags()) {
                    bestTag = Math.max(bestTag, Pinyin.matchScore(word, tag));
                }
                score += bestTag * PINYIN_TAG_BONUS;
            }
        }
        if (score <= 0) {
            for (String word : words) {
                if (doc.rawText().contains(word.toLowerCase())) {
                    score = 0.01; // 仅子串兜底召回，排在所有真实相关结果之后
                    break;
                }
            }
        }
        return score;
    }

    private Map<Long, List<String>> loadTags(String table, String fkColumn, List<Long> ids) {
        Map<Long, List<String>> map = new HashMap<>();
        if (ids.isEmpty()) {
            return map;
        }
        // 表名/列名只来自内部常量调用，不接受外部输入拼接
        for (int from = 0; from < ids.size(); from += 200) {
            List<Long> batch = ids.subList(from, Math.min(from + 200, ids.size()));
            String placeholders = String.join(",",
                    java.util.Collections.nCopies(batch.size(), "?"));
            try {
                List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                        "SELECT x." + fkColumn + " AS owner_id, t.name AS name FROM " + table
                                + " x JOIN tags t ON t.id = x.tag_id WHERE x." + fkColumn
                                + " IN (" + placeholders + ")",
                        batch.toArray());
                for (Map<String, Object> row : rows) {
                    Object owner = row.get("owner_id") != null ? row.get("owner_id") : row.get("OWNER_ID");
                    Object name = row.get("name") != null ? row.get("name") : row.get("NAME");
                    if (owner instanceof Number num && name != null) {
                        map.computeIfAbsent(num.longValue(), k -> new ArrayList<>())
                                .add(String.valueOf(name));
                    }
                }
            } catch (Exception ignored) {
                // 标签表异常时降级为无标签搜索
            }
        }
        return map;
    }

    private List<String> splitWords(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return List.of();
        }
        return List.of(keyword.trim().split("\\s+"));
    }

    private void sortArticles(List<Article> articles, Map<Long, Double> scores, String sort) {
        switch (sort == null ? "relevance" : sort) {
            case "latest" -> articles.sort(Comparator.comparing(Article::getCreatedAt,
                    Comparator.nullsLast(Comparator.naturalOrder())).reversed());
            case "hot" -> articles.sort(Comparator.comparingInt(
                    (Article a) -> nz(a.getViewCount()) + nz(a.getLikeCount()) * 5).reversed());
            case "likes" -> articles.sort(Comparator.comparingInt(
                    (Article a) -> nz(a.getLikeCount())).reversed());
            default -> articles.sort(Comparator
                    .comparingDouble((Article a) -> scores.getOrDefault(a.getId(), 0.0)).reversed()
                    .thenComparing(Comparator.comparingInt(
                            (Article a) -> nz(a.getViewCount()) + nz(a.getLikeCount()) * 5).reversed()));
        }
    }

    private void sortVideos(List<Video> videos, Map<Long, Double> scores, String sort) {
        switch (sort == null ? "relevance" : sort) {
            case "latest" -> videos.sort(Comparator.comparing(Video::getCreatedAt,
                    Comparator.nullsLast(Comparator.naturalOrder())).reversed());
            case "hot" -> videos.sort(Comparator.comparingInt(
                    (Video v) -> nz(v.getViewCount()) + nz(v.getLikeCount()) * 5).reversed());
            case "likes" -> videos.sort(Comparator.comparingInt(
                    (Video v) -> nz(v.getLikeCount())).reversed());
            default -> videos.sort(Comparator
                    .comparingDouble((Video v) -> scores.getOrDefault(v.getId(), 0.0)).reversed()
                    .thenComparing(Comparator.comparingInt(
                            (Video v) -> nz(v.getViewCount()) + nz(v.getLikeCount()) * 5).reversed()));
        }
    }

    private <T> List<T> slice(List<T> list, int page, int size) {
        int from = Math.min(Math.max(0, (page - 1) * size), list.size());
        int to = Math.min(from + Math.max(1, size), list.size());
        return new ArrayList<>(list.subList(from, to));
    }

    private double round4(double v) {
        return Math.round(v * 10000.0) / 10000.0;
    }

    private int nz(Integer v) {
        return v == null ? 0 : v;
    }
}
