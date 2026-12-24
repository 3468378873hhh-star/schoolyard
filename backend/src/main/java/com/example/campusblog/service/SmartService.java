package com.example.campusblog.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.campusblog.entity.Article;
import com.example.campusblog.mapper.ArticleMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 本地智能服务（v2.0.0）：抽取式摘要、评论情感分析、个性化推荐。
 * 全部基于本地算法（词频 / 情感词典 / 分类与关注加权），不调用任何外部服务。
 *
 * 【LLM 预留】未来如需接入大语言模型，可在此处新增接口（如 LlmSummaryProvider），
 * 由配置开关决定走本地算法还是 LLM；当前版本不做任何外部调用。
 */
@Service
public class SmartService {

    private final ArticleMapper articleMapper;
    private final JdbcTemplate jdbcTemplate;

    public SmartService(ArticleMapper articleMapper, JdbcTemplate jdbcTemplate) {
        this.articleMapper = articleMapper;
        this.jdbcTemplate = jdbcTemplate;
    }

    // ---------- 抽取式摘要 ----------

    private static final Set<String> STOP_WORDS = Set.of(
            "的", "了", "是", "在", "和", "与", "或", "也", "都", "就", "而", "及", "等", "之", "中", "为", "对",
            "我们", "你们", "他们", "自己", "这个", "那个", "一个", "一些", "可以", "没有", "不是", "就是",
            "已经", "通过", "进行", "使用", "需要", "如果", "因为", "所以", "但是", "然后", "这样", "什么",
            "如何", "以及", "还有", "非常", "比较", "the", "and", "for", "with", "this", "that", "from");

    /**
     * 抽取式摘要：去 HTML → 按句切分 → 关键词词频打分 → 取 top3 句按原文顺序拼成摘要。
     * 返回 {summary, keyPoints:[句...], keywords:[{word,count}...]}
     */
    public Map<String, Object> summarize(Article article) {
        String text = stripHtml((article.getTitle() == null ? "" : article.getTitle() + "。")
                + (article.getContent() == null ? "" : article.getContent()));
        List<String> sentences = splitSentences(text);
        Map<String, Integer> keywordCounts = extractKeywords(text);
        List<Map<String, Object>> keywords = keywordCounts.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(10)
                .map(e -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("word", e.getKey());
                    m.put("count", e.getValue());
                    return m;
                })
                .collect(Collectors.toList());

        Map<String, Object> result = new LinkedHashMap<>();
        if (sentences.isEmpty()) {
            result.put("summary", article.getSummary() == null ? "" : article.getSummary());
            result.put("keyPoints", List.of());
            result.put("keywords", keywords);
            return result;
        }
        // 句子打分：包含的关键词词频之和 / sqrt(句长)，避免长句天然占优
        List<int[]> scored = new ArrayList<>(); // [index, score*1000]
        for (int i = 0; i < sentences.size(); i++) {
            String s = sentences.get(i);
            double score = 0;
            for (Map.Entry<String, Integer> e : keywordCounts.entrySet()) {
                if (s.contains(e.getKey())) {
                    score += e.getValue();
                }
            }
            score = score / Math.sqrt(Math.max(1, s.length()));
            scored.add(new int[]{i, (int) (score * 1000)});
        }
        List<Integer> topIdx = scored.stream()
                .sorted(Comparator.comparingInt((int[] a) -> a[1]).reversed())
                .limit(3)
                .map(a -> a[0])
                .sorted()
                .collect(Collectors.toList());
        List<String> keyPoints = topIdx.stream().map(sentences::get).collect(Collectors.toList());
        result.put("summary", String.join("", keyPoints));
        result.put("keyPoints", keyPoints);
        result.put("keywords", keywords);
        return result;
    }

    static String stripHtml(String html) {
        if (html == null) {
            return "";
        }
        return html.replaceAll("(?is)<script.*?</script>", " ")
                .replaceAll("(?is)<style.*?</style>", " ")
                .replaceAll("<[^>]+>", " ")
                .replace("&nbsp;", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private List<String> splitSentences(String text) {
        List<String> sentences = new ArrayList<>();
        for (String part : text.split("(?<=[。！？!?；;])")) {
            String s = part.trim();
            if (s.length() >= 6) {
                sentences.add(s);
            }
        }
        if (sentences.isEmpty() && !text.isBlank()) {
            sentences.add(text.length() > 200 ? text.substring(0, 200) : text);
        }
        return sentences;
    }

    /**
     * 关键词提取：中文 2-4 字 ngram 词频 + 英文单词词频，停用词过滤。
     * ngram 优先保留高频长词：先统计 2/3/4 gram，再去掉被更长高频词覆盖的短词。
     */
    private Map<String, Integer> extractKeywords(String text) {
        Map<String, Integer> counts = new HashMap<>();
        // 英文单词
        for (String w : text.toLowerCase().split("[^a-z0-9]+")) {
            if (w.length() >= 3 && !STOP_WORDS.contains(w)) {
                counts.merge(w, 1, Integer::sum);
            }
        }
        // 中文连续片段做 2-4 gram
        StringBuilder seg = new StringBuilder();
        List<String> segments = new ArrayList<>();
        for (char c : text.toCharArray()) {
            if (c >= '一' && c <= '鿿') {
                seg.append(c);
            } else {
                if (seg.length() > 0) {
                    segments.add(seg.toString());
                    seg.setLength(0);
                }
            }
        }
        if (seg.length() > 0) {
            segments.add(seg.toString());
        }
        for (String s : segments) {
            for (int n = 2; n <= 4; n++) {
                for (int i = 0; i + n <= s.length(); i++) {
                    String gram = s.substring(i, i + n);
                    if (!STOP_WORDS.contains(gram) && !containsStopChar(gram)) {
                        counts.merge(gram, 1, Integer::sum);
                    }
                }
            }
        }
        // 只保留出现 >=2 次的（短文本放宽到 >=1 的英文词与 2gram）
        Map<String, Integer> filtered = new HashMap<>();
        counts.forEach((w, c) -> {
            if (c >= 2 || (w.length() <= 3 && c >= 1 && isAscii(w))) {
                filtered.put(w, c);
            }
        });
        if (filtered.isEmpty()) {
            counts.forEach((w, c) -> {
                if (w.length() == 2) {
                    filtered.put(w, c);
                }
            });
        }
        // 去掉被更长词包含且频次不高于长词的短词，减少碎片
        List<String> words = new ArrayList<>(filtered.keySet());
        words.sort(Comparator.comparingInt(String::length).reversed());
        Map<String, Integer> result = new LinkedHashMap<>();
        for (String w : words) {
            boolean covered = false;
            for (String kept : result.keySet()) {
                if (kept.contains(w) && filtered.get(w) <= filtered.get(kept)) {
                    covered = true;
                    break;
                }
            }
            if (!covered) {
                result.put(w, filtered.get(w));
            }
            if (result.size() >= 30) {
                break;
            }
        }
        return result;
    }

    private boolean containsStopChar(String gram) {
        for (char c : gram.toCharArray()) {
            if ("的了是在和与或也都就而及等之".indexOf(c) >= 0) {
                return true;
            }
        }
        return false;
    }

    private boolean isAscii(String w) {
        return w.chars().allMatch(c -> c < 128);
    }

    // ---------- 评论情感分析（词典法） ----------

    private static final List<String> POSITIVE_WORDS = List.of(
            "好", "棒", "赞", "喜欢", "优秀", "精彩", "感谢", "学到", "有用", "推荐", "支持", "开心",
            "不错", "厉害", "完美", "收获", "期待", "加油", "清晰", "详细", "实用", "有趣", "感动",
            "nice", "good", "great", "love", "thanks", "awesome");
    private static final List<String> NEGATIVE_WORDS = List.of(
            "差", "烂", "讨厌", "失望", "无聊", "没用", "错误", "垃圾", "糟糕", "看不懂", "太难",
            "问题", "bug", "报错", "失败", "不好", "反感", "枯燥", "浪费", "bad", "poor", "hate");

    /** 对文章评论做情感词典打分 */
    public Map<String, Object> sentiment(Long articleId) {
        List<String> contents = jdbcTemplate.queryForList(
                "SELECT content FROM comments WHERE article_id = ? AND status = 1",
                String.class, articleId);
        int positive = 0, neutral = 0, negative = 0;
        for (String content : contents) {
            if (content == null) {
                neutral++;
                continue;
            }
            int score = 0;
            String lower = content.toLowerCase();
            for (String w : POSITIVE_WORDS) {
                if (lower.contains(w)) {
                    score++;
                }
            }
            for (String w : NEGATIVE_WORDS) {
                if (lower.contains(w)) {
                    score--;
                }
            }
            if (score > 0) {
                positive++;
            } else if (score < 0) {
                negative++;
            } else {
                neutral++;
            }
        }
        int total = contents.size();
        double positiveRate = total == 0 ? 0 : Math.round(positive * 1000.0 / total) / 1000.0;
        double negativeRate = total == 0 ? 0 : Math.round(negative * 1000.0 / total) / 1000.0;
        String suggestion;
        if (total == 0) {
            suggestion = "暂无评论，邀请读者留下第一条评论吧";
        } else if (negativeRate >= 0.4) {
            suggestion = "负面评论占比较高，建议作者查看评论并回应读者疑问";
        } else if (positiveRate >= 0.6) {
            suggestion = "读者反响积极，可以考虑写续篇或系列文章";
        } else {
            suggestion = "评论以中性讨论为主，可以在文末抛出问题引导互动";
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("positive", positive);
        result.put("neutral", neutral);
        result.put("negative", negative);
        result.put("total", total);
        result.put("positiveRate", positiveRate);
        result.put("negativeRate", negativeRate);
        result.put("suggestion", suggestion);
        return result;
    }

    // ---------- 个性化推荐 ----------

    /**
     * 基于用户点赞/收藏文章的分类偏好 + 关注作者加权推荐（排除已点赞/收藏）。
     * 冷启动（无 userId 或无行为）返回热门文章。
     * 返回 {articles, reasons:{articleId: 推荐理由}}
     */
    public Map<String, Object> recommend(Long userId, int limit) {
        int lim = Math.max(1, Math.min(limit, 20));
        List<Article> candidates = articleMapper.selectList(new LambdaQueryWrapper<Article>()
                .eq(Article::getStatus, 1)
                .orderByDesc(Article::getViewCount)
                .last("LIMIT 200"));

        Map<String, Object> result = new LinkedHashMap<>();
        Map<String, String> reasons = new LinkedHashMap<>();

        Set<Long> excludeIds = new HashSet<>();
        Map<Long, Integer> categoryWeight = new HashMap<>();
        Set<Long> followedAuthors = new HashSet<>();
        if (userId != null) {
            List<Long> likedIds = jdbcTemplate.queryForList(
                    "SELECT article_id FROM article_likes WHERE user_id = ?", Long.class, userId);
            List<Long> favIds = jdbcTemplate.queryForList(
                    "SELECT article_id FROM article_favorites WHERE user_id = ?", Long.class, userId);
            excludeIds.addAll(likedIds);
            excludeIds.addAll(favIds);
            if (!excludeIds.isEmpty()) {
                List<Article> history = articleMapper.selectBatchIds(excludeIds);
                for (Article a : history) {
                    if (a.getCategoryId() != null) {
                        categoryWeight.merge(a.getCategoryId(), 1, Integer::sum);
                    }
                }
            }
            followedAuthors.addAll(jdbcTemplate.queryForList(
                    "SELECT follow_id FROM follows WHERE user_id = ?", Long.class, userId));
        }

        boolean coldStart = categoryWeight.isEmpty() && followedAuthors.isEmpty();
        List<Article> picked;
        if (coldStart) {
            picked = candidates.stream()
                    .filter(a -> !excludeIds.contains(a.getId()))
                    .sorted(Comparator.comparingInt((Article a) -> hotScore(a)).reversed())
                    .limit(lim)
                    .collect(Collectors.toList());
            picked.forEach(a -> reasons.put(String.valueOf(a.getId()), "热门推荐"));
        } else {
            picked = candidates.stream()
                    .filter(a -> !excludeIds.contains(a.getId()))
                    .sorted(Comparator.comparingDouble(
                            (Article a) -> recommendScore(a, categoryWeight, followedAuthors)).reversed())
                    .limit(lim)
                    .collect(Collectors.toList());
            for (Article a : picked) {
                if (a.getAuthorId() != null && followedAuthors.contains(a.getAuthorId())) {
                    reasons.put(String.valueOf(a.getId()), "来自你关注的作者");
                } else if (a.getCategoryId() != null && categoryWeight.containsKey(a.getCategoryId())) {
                    reasons.put(String.valueOf(a.getId()), "你常看的分类");
                } else {
                    reasons.put(String.valueOf(a.getId()), "热门推荐");
                }
            }
        }
        result.put("articles", picked);
        result.put("reasons", reasons);
        return result;
    }

    private int hotScore(Article a) {
        return nz(a.getViewCount()) + nz(a.getLikeCount()) * 5 + nz(a.getCommentCount()) * 3;
    }

    private double recommendScore(Article a, Map<Long, Integer> categoryWeight, Set<Long> followedAuthors) {
        double score = Math.log1p(hotScore(a));
        if (a.getCategoryId() != null) {
            score += categoryWeight.getOrDefault(a.getCategoryId(), 0) * 2.0;
        }
        if (a.getAuthorId() != null && followedAuthors.contains(a.getAuthorId())) {
            score += 3.0;
        }
        return score;
    }

    private int nz(Integer v) {
        return v == null ? 0 : v;
    }
}
