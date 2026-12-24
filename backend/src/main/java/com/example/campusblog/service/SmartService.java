package com.example.campusblog.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.campusblog.entity.Article;
import com.example.campusblog.mapper.ArticleMapper;
import com.example.campusblog.util.TextTokens;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 本地智能服务（v2.1.0 算法升级）：抽取式摘要、评论情感分析、个性化推荐。
 * 全部基于本地算法，不调用任何外部服务：
 *  - 摘要：TextRank 句子图 + MMR 去重选句；关键词 TextRank 词图。
 *  - 情感：扩充词典 + 否定翻转 + 程度副词加权 + 表情符号权重。
 *  - 推荐：兴趣画像向量（标签+分类，行为权重 x 时间衰减）余弦相似度
 *    + 轻量协同过滤（共同点赞/收藏共现）+ 关注加权 + 探索位。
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

    // ================= 抽取式摘要：TextRank + MMR =================

    private static final Set<String> STOP_WORDS = Set.of(
            "的", "了", "是", "在", "和", "与", "或", "也", "都", "就", "而", "及", "等", "之", "中", "为", "对",
            "我们", "你们", "他们", "自己", "这个", "那个", "一个", "一些", "可以", "没有", "不是", "就是",
            "已经", "通过", "进行", "使用", "需要", "如果", "因为", "所以", "但是", "然后", "这样", "什么",
            "如何", "以及", "还有", "非常", "比较", "the", "and", "for", "with", "this", "that", "from");

    /**
     * 抽取式摘要：去 HTML → 按句切分 → TextRank 句子图打分 → MMR 去重选 top3 句
     * 按原文顺序拼成摘要。短文章（<=3 句）直接全选。
     * 返回 {summary, keyPoints:[句...], keywords:[{word,count}...]}
     */
    public Map<String, Object> summarize(Article article) {
        // 关键词用标题+正文；选句只用正文，避免标题句占用摘要名额
        String text = TextTokens.stripHtml((article.getTitle() == null ? "" : article.getTitle() + "。")
                + (article.getContent() == null ? "" : article.getContent()));
        String body = TextTokens.stripHtml(article.getContent());
        List<String> sentences = splitSentences(body.isBlank() ? text : body);
        List<Map<String, Object>> keywords = rankKeywords(text, sentences);

        Map<String, Object> result = new LinkedHashMap<>();
        if (sentences.isEmpty()) {
            result.put("summary", article.getSummary() == null ? "" : article.getSummary());
            result.put("keyPoints", List.of());
            result.put("keywords", keywords);
            return result;
        }
        List<Integer> pickedIdx;
        if (sentences.size() <= 3) {
            pickedIdx = new ArrayList<>();
            for (int i = 0; i < sentences.size(); i++) {
                pickedIdx.add(i);
            }
        } else {
            double[] rank = textRankSentences(sentences);
            pickedIdx = mmrSelect(sentences, rank, 3, 0.7);
            pickedIdx.sort(Integer::compareTo);
        }
        List<String> picked = pickedIdx.stream().map(sentences::get).collect(Collectors.toList());
        // 去重（v2.5.0）：summary 与 keyPoints 不再重复同一批句子。
        // 有作者摘要时用作者摘要，keyPoints 为抽取句；否则 summary 取首个抽取句
        // （截断 160 字），keyPoints 取其余抽取句。短文也不再整篇复制。
        String authorSummary = article.getSummary() == null ? "" : article.getSummary().trim();
        String summary;
        List<String> keyPoints;
        if (!authorSummary.isBlank()) {
            summary = authorSummary;
            keyPoints = picked.stream()
                    .filter(s -> !summary.contains(s) && !s.contains(summary))
                    .collect(Collectors.toList());
        } else if (!picked.isEmpty()) {
            String first = picked.get(0);
            summary = first.length() > 160 ? first.substring(0, 160) + "…" : first;
            keyPoints = new ArrayList<>(picked.subList(1, picked.size()));
        } else {
            summary = "";
            keyPoints = List.of();
        }
        result.put("summary", summary);
        result.put("keyPoints", keyPoints);
        result.put("keywords", keywords);
        return result;
    }

    /**
     * TextRank 句子图：节点为句子，边权 = 共同词数 / (log|Si| + log|Sj|)
     * （经典 TextRank 归一，避免长句天然占优）；阻尼系数 0.85 迭代至收敛。
     * 返回归一化到 [0,1] 的句子重要度。
     */
    private double[] textRankSentences(List<String> sentences) {
        int n = sentences.size();
        List<Set<String>> tokenSets = new ArrayList<>(n);
        for (String s : sentences) {
            tokenSets.add(new HashSet<>(TextTokens.tokenize(s, STOP_WORDS)));
        }
        double[][] sim = new double[n][n];
        double[] outSum = new double[n];
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                Set<String> a = tokenSets.get(i);
                Set<String> b = tokenSets.get(j);
                if (a.isEmpty() || b.isEmpty()) {
                    continue;
                }
                int common = 0;
                Set<String> smaller = a.size() <= b.size() ? a : b;
                Set<String> larger = smaller == a ? b : a;
                for (String w : smaller) {
                    if (larger.contains(w)) {
                        common++;
                    }
                }
                if (common == 0) {
                    continue;
                }
                double w = common / (Math.log(Math.max(2, a.size())) + Math.log(Math.max(2, b.size())));
                sim[i][j] = w;
                sim[j][i] = w;
                outSum[i] += w;
                outSum[j] += w;
            }
        }
        double[] rank = pageRank(sim, outSum);
        double max = 0;
        for (double r : rank) {
            max = Math.max(max, r);
        }
        if (max > 0) {
            for (int i = 0; i < n; i++) {
                rank[i] /= max;
            }
        }
        return rank;
    }

    /** 通用 PageRank/TextRank 迭代：阻尼 0.85，收敛阈值 1e-4，上限 100 轮 */
    private double[] pageRank(double[][] weight, double[] outSum) {
        int n = outSum.length;
        double d = 0.85;
        double[] rank = new double[n];
        Arrays.fill(rank, 1.0);
        for (int iter = 0; iter < 100; iter++) {
            double[] next = new double[n];
            double maxDelta = 0;
            for (int i = 0; i < n; i++) {
                double sum = 0;
                for (int j = 0; j < n; j++) {
                    if (j != i && weight[j][i] > 0 && outSum[j] > 0) {
                        sum += weight[j][i] / outSum[j] * rank[j];
                    }
                }
                next[i] = (1 - d) + d * sum;
                maxDelta = Math.max(maxDelta, Math.abs(next[i] - rank[i]));
            }
            rank = next;
            if (maxDelta < 1e-4) {
                break;
            }
        }
        return rank;
    }

    /**
     * MMR（Maximal Marginal Relevance）选句：
     * score = lambda * 相关性(TextRank) - (1-lambda) * 与已选句的最大相似度(Jaccard)，
     * 兼顾重要与不重复。lambda=0.7。
     */
    private List<Integer> mmrSelect(List<String> sentences, double[] relevance, int k, double lambda) {
        int n = sentences.size();
        List<Set<String>> tokenSets = new ArrayList<>(n);
        for (String s : sentences) {
            tokenSets.add(new HashSet<>(TextTokens.tokenize(s, STOP_WORDS)));
        }
        List<Integer> selected = new ArrayList<>();
        boolean[] used = new boolean[n];
        while (selected.size() < Math.min(k, n)) {
            int best = -1;
            double bestScore = -Double.MAX_VALUE;
            for (int i = 0; i < n; i++) {
                if (used[i]) {
                    continue;
                }
                double redundancy = 0;
                for (int sel : selected) {
                    redundancy = Math.max(redundancy, jaccard(tokenSets.get(i), tokenSets.get(sel)));
                }
                double score = lambda * relevance[i] - (1 - lambda) * redundancy;
                if (score > bestScore) {
                    bestScore = score;
                    best = i;
                }
            }
            if (best < 0) {
                break;
            }
            used[best] = true;
            selected.add(best);
        }
        return selected;
    }

    private double jaccard(Set<String> a, Set<String> b) {
        if (a.isEmpty() || b.isEmpty()) {
            return 0;
        }
        int common = 0;
        for (String w : a) {
            if (b.contains(w)) {
                common++;
            }
        }
        int union = a.size() + b.size() - common;
        return union == 0 ? 0 : (double) common / union;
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
     * 关键词提取：先按 ngram 词频生成候选词，再建 TextRank 词图
     * （同句共现连边）迭代打分，按图重要度排序取 top10；
     * 词图无边（极短文本）时退回纯词频排序。count 仍为原文词频。
     */
    private List<Map<String, Object>> rankKeywords(String text, List<String> sentences) {
        Map<String, Integer> counts = extractKeywordCounts(text);
        if (counts.isEmpty()) {
            return List.of();
        }
        List<String> words = new ArrayList<>(counts.keySet());
        Map<String, Double> score = textRankWords(words, sentences);
        Comparator<String> byScore = Comparator
                .comparingDouble((String w) -> score.getOrDefault(w, 0.0)).reversed()
                .thenComparing(Comparator.comparingInt((String w) -> counts.get(w)).reversed());
        words.sort(byScore);
        // 去碎片（v2.5.0 加强）：与已选词互为子串、或字符 bigram 高度重叠的
        // ngram 碎片一律丢弃（如已选「校园生活」则丢「园生活」「校园生」）
        List<String> kept = new ArrayList<>();
        for (String w : words) {
            boolean fragment = false;
            for (String k : kept) {
                if (w.contains(k) || k.contains(w) || bigramJaccard(w, k) > 0.5) {
                    fragment = true;
                    break;
                }
            }
            if (!fragment) {
                kept.add(w);
            }
            if (kept.size() >= 10) {
                break;
            }
        }
        return kept.stream()
                .map(w -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("word", w);
                    m.put("count", counts.get(w));
                    return m;
                })
                .collect(Collectors.toList());
    }

    /** TextRank 词图：候选词同句共现连无向边，阻尼 0.85 迭代 */
    private Map<String, Double> textRankWords(List<String> words, List<String> sentences) {
        int n = words.size();
        double[][] weight = new double[n][n];
        double[] outSum = new double[n];
        List<String> lowerSentences = sentences.stream()
                .map(String::toLowerCase).collect(Collectors.toList());
        for (String sentence : lowerSentences) {
            List<Integer> present = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                if (sentence.contains(words.get(i))) {
                    present.add(i);
                }
            }
            for (int i = 0; i < present.size(); i++) {
                for (int j = i + 1; j < present.size(); j++) {
                    int a = present.get(i);
                    int b = present.get(j);
                    if (weight[a][b] == 0) {
                        weight[a][b] = 1;
                        weight[b][a] = 1;
                        outSum[a]++;
                        outSum[b]++;
                    }
                }
            }
        }
        boolean hasEdge = false;
        for (double s : outSum) {
            if (s > 0) {
                hasEdge = true;
                break;
            }
        }
        Map<String, Double> result = new HashMap<>();
        if (!hasEdge) {
            return result; // 调用方退回词频排序
        }
        double[] rank = pageRank(weight, outSum);
        for (int i = 0; i < n; i++) {
            result.put(words.get(i), rank[i]);
        }
        return result;
    }

    /**
     * 候选关键词：中文 2-4 字 ngram 词频 + 英文单词词频，停用词过滤；
     * 去掉被更长高频词覆盖的短词，减少碎片（沿用 v2.0.0 逻辑）。
     */
    private Map<String, Integer> extractKeywordCounts(String text) {
        Map<String, Integer> counts = new HashMap<>();
        for (String w : text.toLowerCase().split("[^a-z0-9]+")) {
            if (w.length() >= 3 && !STOP_WORDS.contains(w)) {
                counts.merge(w, 1, Integer::sum);
            }
        }
        StringBuilder seg = new StringBuilder();
        List<String> segments = new ArrayList<>();
        for (char c : text.toCharArray()) {
            if (TextTokens.isChinese(c)) {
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
            // 停用字表（v2.5.0 扩充）：含虚词/代词/语气词的 ngram 多为碎片
            if ("的了是在和与或也都就而及等之们很这那我你他她它个上中下里到去来把被让给从向于以不没还有要会能可对为着过地得么呢吧啊哦嗯其此该每各某何怎哪谁什".indexOf(c) >= 0) {
                return true;
            }
        }
        return false;
    }

    /** 两词字符 bigram 的 Jaccard 相似度，用于关键词碎片去重 */
    private double bigramJaccard(String a, String b) {
        if (a.length() < 2 || b.length() < 2) {
            return 0;
        }
        Set<String> ga = new HashSet<>();
        Set<String> gb = new HashSet<>();
        for (int i = 0; i + 2 <= a.length(); i++) {
            ga.add(a.substring(i, i + 2));
        }
        for (int i = 0; i + 2 <= b.length(); i++) {
            gb.add(b.substring(i, i + 2));
        }
        long common = ga.stream().filter(gb::contains).count();
        int union = ga.size() + gb.size() - (int) common;
        return union == 0 ? 0 : (double) common / union;
    }

    private boolean isAscii(String w) {
        return w.chars().allMatch(c -> c < 128);
    }

    // ================= 评论情感分析：词典 + 否定翻转 + 程度副词 + 表情 =================

    /** 正面词表（校园语境，90+ 词）。含否定形式的词（如「不好」）放负面表，
     *  其余否定组合由否定翻转逻辑处理（如「不喜欢」「没收获」）。 */
    private static final List<String> POSITIVE_WORDS = List.of(
            "好", "棒", "赞", "喜欢", "优秀", "精彩", "感谢", "学到", "有用", "推荐", "支持", "开心",
            "不错", "厉害", "完美", "收获", "期待", "加油", "清晰", "详细", "实用", "有趣", "感动",
            "干货", "宝藏", "受益", "启发", "通俗", "易懂", "生动", "形象", "透彻", "扎实", "靠谱",
            "给力", "牛", "强", "绝", "妙", "香", "快乐", "幸福", "温暖", "治愈", "励志", "热血",
            "青春", "美好", "难忘", "珍贵", "感恩", "佩服", "崇拜", "羡慕", "向往", "憧憬", "希望",
            "成功", "进步", "提升", "成长", "突破", "顺利", "幸运", "惊喜", "满意", "舒服", "放松",
            "惬意", "浪漫", "温馨", "和谐", "团结", "友爱", "互助", "分享", "收藏", "转发", "关注",
            "打卡", "上岸", "过关", "满分", "高分", "获奖", "荣誉", "表扬", "鼓励", "肯定", "认可",
            "值得", "必看", "必读", "良心", "用心", "认真", "负责", "耐心", "细心", "贴心", "暖心",
            "nice", "good", "great", "love", "thanks", "awesome", "cool", "perfect", "happy");

    /** 负面词表（校园语境，90+ 词） */
    private static final List<String> NEGATIVE_WORDS = List.of(
            "差", "烂", "讨厌", "失望", "无聊", "没用", "错误", "垃圾", "糟糕", "看不懂", "太难",
            "报错", "失败", "不好", "反感", "枯燥", "浪费", "无语", "难受", "难过", "伤心", "痛苦",
            "焦虑", "迷茫", "压力", "崩溃", "绝望", "后悔", "遗憾", "可惜", "无奈", "心累", "疲惫",
            "困惑", "疑惑", "懵", "晕", "头疼", "头痛", "失眠", "熬夜", "挂科", "不及格", "落榜",
            "淘汰", "被拒", "拒绝", "批评", "指责", "抱怨", "吐槽", "不满", "愤怒", "生气", "恼火",
            "烦躁", "厌烦", "恶心", "反胃", "难吃", "难喝", "脏", "乱", "吵", "挤", "贵", "坑",
            "骗", "假", "水", "敷衍", "糊弄", "抄袭", "作弊", "违规", "处罚", "警告", "通报",
            "迟到", "旷课", "缺勤", "扣分", "重修", "补考", "延毕", "退学", "休学", "劝退", "开除",
            "孤独", "寂寞", "冷漠", "疏远", "误会", "矛盾", "冲突", "争吵", "冷战", "分手", "失恋",
            "bad", "poor", "hate", "boring", "terrible", "awful", "sad", "angry");

    /** 否定词：出现在情感词前 3 字内则翻转极性 */
    private static final String NEGATION_CHARS = "不没无别未非莫勿甭";

    /** 程度副词：强程度 x1.8，弱程度 x0.5（出现在情感词前 4 字内） */
    private static final List<String> STRONG_DEGREE = List.of(
            "非常", "特别", "超级", "极其", "十分", "格外", "尤其", "相当", "无比", "太", "很", "真", "超", "巨");
    private static final List<String> WEAK_DEGREE = List.of(
            "有点", "稍微", "略微", "有些", "比较", "一点点", "略");

    /** 表情符号权重（每出现一次计一次） */
    private static final Map<String, Double> EMOJI_WEIGHTS = buildEmojiWeights();

    private static Map<String, Double> buildEmojiWeights() {
        Map<String, Double> m = new LinkedHashMap<>();
        for (String e : new String[]{"😊", "😄", "😁", "😂", "🤣", "😍", "🥰", "🤩", "😘", "❤️",
                "💖", "💕", "👍", "👏", "🎉", "💯", "🔥", "✨", "🌟", "💪", "🙏", "👌", "🥳", "😎",
                "^_^", "o(*￣▽￣*)o", "(๑•̀ㅂ•́)و"}) {
            m.put(e, 1.0);
        }
        for (String e : new String[]{"😡", "😠", "👎", "💔", "😭", "😢", "😞", "😔", "🤮", "💩",
                "😤", "🙄", "😒", "😖", "😫", "😩", "🥺", "😱", "🤬", "T_T", "TAT", ">_<", "Orz"}) {
            m.put(e, -1.0);
        }
        return m;
    }

    /** 情感词按首字分组、组内长词优先，供最长匹配扫描（避免「不好」与「好」重复计数） */
    private static final Map<Character, List<Map.Entry<String, Double>>> LEXICON_BY_HEAD = buildLexicon();

    private static Map<Character, List<Map.Entry<String, Double>>> buildLexicon() {
        Map<Character, List<Map.Entry<String, Double>>> map = new HashMap<>();
        for (String w : POSITIVE_WORDS) {
            map.computeIfAbsent(w.charAt(0), k -> new ArrayList<>()).add(Map.entry(w, 1.0));
        }
        for (String w : NEGATIVE_WORDS) {
            map.computeIfAbsent(w.charAt(0), k -> new ArrayList<>()).add(Map.entry(w, -1.0));
        }
        map.values().forEach(list -> list.sort(
                Comparator.comparingInt((Map.Entry<String, Double> e) -> e.getKey().length()).reversed()));
        return map;
    }

    /**
     * 单条评论情感打分：最长匹配扫描情感词，逐词应用否定翻转与程度加权，
     * 再叠加表情符号权重。正分偏正面、负分偏负面。
     * 例：「不太好」→ 好被「不」翻转且被「太」加强 ≈ -1.8；
     *     「非常有用😊」→ 1x1.8 + 1 = 2.8。
     */
    static double sentimentScore(String content) {
        if (content == null || content.isBlank()) {
            return 0;
        }
        String text = content.toLowerCase();
        double score = 0;
        int i = 0;
        while (i < text.length()) {
            List<Map.Entry<String, Double>> candidates = LEXICON_BY_HEAD.get(text.charAt(i));
            boolean matched = false;
            if (candidates != null) {
                for (Map.Entry<String, Double> e : candidates) {
                    String word = e.getKey();
                    if (text.startsWith(word, i)) {
                        double polarity = e.getValue();
                        String before = text.substring(Math.max(0, i - 4), i);
                        // 否定翻转：情感词前 3 字内含否定词
                        String negWindow = before.length() > 3
                                ? before.substring(before.length() - 3) : before;
                        for (char c : negWindow.toCharArray()) {
                            if (NEGATION_CHARS.indexOf(c) >= 0) {
                                polarity = -polarity;
                                break;
                            }
                        }
                        // 程度副词加权：情感词前 4 字内
                        double factor = 1.0;
                        for (String d : STRONG_DEGREE) {
                            if (before.contains(d)) {
                                factor = 1.8;
                                break;
                            }
                        }
                        if (factor == 1.0) {
                            for (String d : WEAK_DEGREE) {
                                if (before.contains(d)) {
                                    factor = 0.5;
                                    break;
                                }
                            }
                        }
                        score += polarity * factor;
                        i += word.length();
                        matched = true;
                        break;
                    }
                }
            }
            if (!matched) {
                i++;
            }
        }
        for (Map.Entry<String, Double> e : EMOJI_WEIGHTS.entrySet()) {
            int from = 0;
            int idx;
            while ((idx = text.indexOf(e.getKey().toLowerCase(), from)) >= 0) {
                score += e.getValue();
                from = idx + e.getKey().length();
            }
        }
        return score;
    }

    /** 对文章评论做情感词典打分（返回结构与 v2.0.0 一致，另附 avgScore） */
    public Map<String, Object> sentiment(Long articleId) {
        List<String> contents = jdbcTemplate.queryForList(
                "SELECT content FROM comments WHERE article_id = ? AND status = 1",
                String.class, articleId);
        int positive = 0, neutral = 0, negative = 0;
        double totalScore = 0;
        for (String content : contents) {
            double score = sentimentScore(content);
            totalScore += score;
            if (score > 0.3) {
                positive++;
            } else if (score < -0.3) {
                negative++;
            } else {
                neutral++;
            }
        }
        int total = contents.size();
        double positiveRate = total == 0 ? 0 : Math.round(positive * 1000.0 / total) / 1000.0;
        double negativeRate = total == 0 ? 0 : Math.round(negative * 1000.0 / total) / 1000.0;
        double neutralRate = total == 0 ? 0 : Math.round(neutral * 1000.0 / total) / 1000.0;
        // 结论按实际占比最大者生成并带百分比，与数据一致（v2.5.0）
        String suggestion;
        if (total == 0) {
            suggestion = "暂无评论，邀请读者留下第一条评论吧";
        } else if (negative >= positive && negative >= neutral && negativeRate >= 0.3) {
            suggestion = "负面评论占比最高（" + Math.round(negativeRate * 100)
                    + "%），建议作者查看评论并回应读者疑问";
        } else if (positive >= neutral && positive >= negative) {
            suggestion = "正面评论占比最高（" + Math.round(positiveRate * 100)
                    + "%），读者反响积极，可以考虑写续篇或系列文章";
        } else {
            suggestion = "中性评论占比最高（" + Math.round(neutralRate * 100)
                    + "%），以讨论为主，可以在文末抛出问题引导互动";
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("positive", positive);
        result.put("neutral", neutral);
        result.put("negative", negative);
        result.put("total", total);
        result.put("positiveRate", positiveRate);
        result.put("neutralRate", neutralRate);
        result.put("negativeRate", negativeRate);
        result.put("avgScore", total == 0 ? 0 : Math.round(totalScore * 100.0 / total) / 100.0);
        result.put("suggestion", suggestion);
        return result;
    }

    // ================= 个性化推荐：画像向量 + 协同过滤 + 探索位 =================

    /** 行为权重：收藏 > 点赞 > 评论 > 浏览 */
    private static final double W_FAVORITE = 5.0;
    private static final double W_LIKE = 3.0;
    private static final double W_COMMENT = 2.0;
    private static final double W_VIEW = 1.0;
    /** 时间衰减半衰期（天）：exp(-ln2 * ageDays / 14) */
    private static final double HALF_LIFE_DAYS = 14.0;
    /** 分类维度相对标签维度的权重 */
    private static final double CATEGORY_WEIGHT = 0.6;

    private record Behavior(long articleId, double weight, LocalDateTime at) {
    }

    /**
     * 个性化推荐：
     *  1) 兴趣画像：点赞/收藏/评论/浏览行为（权重 x 14 天半衰期衰减）累加到
     *     文章的标签与分类维度，得到用户向量；
     *  2) 候选文章以标签+分类向量与画像做余弦相似度；
     *  3) 轻量协同过滤：与目标用户共同点赞/收藏的其他用户（余弦相似度）
     *     喜欢的文章按相似度加分；
     *  4) 关注作者加权、已读降权（x0.35）、已点赞/收藏及本人文章排除；
     *  5) 冷启动（无行为无关注）按热门（浏览/点赞/评论加权）+新鲜度；
     *  6) 个性化结果保留 1-2 个探索位（与画像弱相关但热门/新文章），防信息茧房。
     * 返回 {articles, reasons:{articleId:理由}, scores:{articleId:得分}}，
     * 文章对象同时填充 score/reason 字段。
     */
    public Map<String, Object> recommend(Long userId, int limit) {
        int lim = Math.max(1, Math.min(limit, 20));
        // 候选只查卡片字段（不含正文 content，v2.5.0 减负），上限 300
        List<Article> candidates = articleMapper.selectList(new LambdaQueryWrapper<Article>()
                .select(Article::getId, Article::getTitle, Article::getSummary,
                        Article::getCategoryId, Article::getAuthorId, Article::getCoverImage,
                        Article::getViewCount, Article::getLikeCount, Article::getCommentCount,
                        Article::getStatus, Article::getCreatedAt, Article::getUpdatedAt)
                .eq(Article::getStatus, 1)
                .orderByDesc(Article::getViewCount)
                .last("LIMIT 300"));
        Map<Long, Article> candidateById = new HashMap<>();
        for (Article a : candidates) {
            candidateById.put(a.getId(), a);
        }

        // ---- 收集用户行为 ----
        Set<Long> excludeIds = new HashSet<>();   // 已点赞/收藏
        Set<Long> readIds = new HashSet<>();      // 已浏览（降权）
        Set<Long> followedAuthors = new HashSet<>();
        List<Behavior> behaviors = new ArrayList<>();
        if (userId != null) {
            for (Map<String, Object> row : safeRows(
                    "SELECT article_id, created_at FROM article_favorites WHERE user_id = ?", userId)) {
                long aid = toLong(row.get("article_id"));
                excludeIds.add(aid);
                behaviors.add(new Behavior(aid, W_FAVORITE, toTime(row.get("created_at"))));
            }
            for (Map<String, Object> row : safeRows(
                    "SELECT article_id, created_at FROM article_likes WHERE user_id = ?", userId)) {
                long aid = toLong(row.get("article_id"));
                excludeIds.add(aid);
                behaviors.add(new Behavior(aid, W_LIKE, toTime(row.get("created_at"))));
            }
            Map<Long, Integer> commentCap = new HashMap<>();
            for (Map<String, Object> row : safeRows(
                    "SELECT article_id, created_at FROM comments WHERE user_id = ? AND status = 1 "
                            + "ORDER BY created_at DESC LIMIT 200", userId)) {
                long aid = toLong(row.get("article_id"));
                if (commentCap.merge(aid, 1, Integer::sum) <= 2) {
                    behaviors.add(new Behavior(aid, W_COMMENT, toTime(row.get("created_at"))));
                }
            }
            Map<Long, Integer> viewCap = new HashMap<>();
            for (Map<String, Object> row : safeRows(
                    "SELECT target_id AS article_id, created_at FROM behavior_events "
                            + "WHERE user_id = ? AND target_type = 'article' "
                            + "AND event_type IN ('view', 'read') "
                            + "ORDER BY created_at DESC LIMIT 300", userId)) {
                long aid = toLong(row.get("article_id"));
                readIds.add(aid);
                if (viewCap.merge(aid, 1, Integer::sum) <= 3) {
                    behaviors.add(new Behavior(aid, W_VIEW, toTime(row.get("created_at"))));
                }
            }
            for (Map<String, Object> row : safeRows(
                    "SELECT follow_id FROM follows WHERE user_id = ?", userId)) {
                followedAuthors.add(toLong(row.get("follow_id")));
            }
        }

        // ---- 标签与分类信息（候选 + 历史文章） ----
        Set<Long> historyIds = behaviors.stream().map(Behavior::articleId).collect(Collectors.toSet());
        Set<Long> tagQueryIds = new HashSet<>(candidateById.keySet());
        tagQueryIds.addAll(historyIds);
        Map<Long, List<String>> tagsByArticle = loadTags(tagQueryIds);
        Map<Long, Long> categoryByArticle = new HashMap<>();
        candidates.forEach(a -> categoryByArticle.put(a.getId(), a.getCategoryId()));
        Set<Long> missingHistory = historyIds.stream()
                .filter(id -> !candidateById.containsKey(id)).collect(Collectors.toSet());
        if (!missingHistory.isEmpty()) {
            try {
                for (Article a : articleMapper.selectBatchIds(missingHistory)) {
                    categoryByArticle.put(a.getId(), a.getCategoryId());
                }
            } catch (Exception ignored) {
                // 历史文章已删除等情况下忽略，不影响推荐主流程
            }
        }
        Map<Long, String> categoryNames = new HashMap<>();
        for (Map<String, Object> row : safeRows("SELECT id, name FROM categories")) {
            categoryNames.put(toLong(row.get("id")), String.valueOf(row.get("name")));
        }

        // ---- 兴趣画像向量：key = tag:名称 / cat:分类ID ----
        Map<String, Double> profile = new HashMap<>();
        LocalDateTime now = LocalDateTime.now();
        for (Behavior b : behaviors) {
            double w = b.weight() * decay(b.at(), now);
            for (String tag : tagsByArticle.getOrDefault(b.articleId(), List.of())) {
                profile.merge("tag:" + tag, w, Double::sum);
            }
            Long cat = categoryByArticle.get(b.articleId());
            if (cat != null) {
                profile.merge("cat:" + cat, w * CATEGORY_WEIGHT, Double::sum);
            }
        }
        double profileNorm = Math.sqrt(profile.values().stream()
                .mapToDouble(v -> v * v).sum());

        // ---- 协同过滤（共现） ----
        Map<Long, Double> cfScore = userId == null ? Map.of()
                : collaborativeScores(userId, excludeIds);
        double cfMax = cfScore.values().stream().mapToDouble(Double::doubleValue).max().orElse(0);

        boolean coldStart = profile.isEmpty() && followedAuthors.isEmpty() && cfScore.isEmpty();

        // ---- 候选打分 ----
        double maxHot = candidates.stream().mapToDouble(this::hotRaw).max().orElse(0);
        Map<Long, Double> scores = new HashMap<>();
        Map<Long, Double> cosines = new HashMap<>();
        List<Article> pool = new ArrayList<>();
        for (Article a : candidates) {
            if (excludeIds.contains(a.getId())) {
                continue;
            }
            if (userId != null && userId.equals(a.getAuthorId())) {
                continue; // 不推荐本人文章
            }
            pool.add(a);
            double hotNorm = maxHot <= 0 ? 0 : Math.log1p(hotRaw(a)) / Math.log1p(maxHot);
            double fresh = freshness(a.getCreatedAt(), now);
            double cos = cosine(profile, profileNorm, a, tagsByArticle);
            cosines.put(a.getId(), cos);
            double score;
            if (coldStart) {
                score = 0.75 * hotNorm + 0.25 * fresh;
            } else {
                double cfNorm = cfMax <= 0 ? 0 : cfScore.getOrDefault(a.getId(), 0.0) / cfMax;
                score = 0.55 * cos + 0.20 * cfNorm + 0.15 * hotNorm + 0.10 * fresh;
                if (a.getAuthorId() != null && followedAuthors.contains(a.getAuthorId())) {
                    score += 0.25;
                }
            }
            if (readIds.contains(a.getId())) {
                score *= 0.35; // 已读降权
            }
            scores.put(a.getId(), score);
        }
        pool.sort(Comparator.comparingDouble(
                (Article a) -> scores.getOrDefault(a.getId(), 0.0)).reversed());

        // ---- 选结果：主体 + 探索位 ----
        int exploreCount = coldStart ? 0 : (lim >= 8 ? 2 : (lim >= 4 ? 1 : 0));
        int mainCount = Math.min(lim - exploreCount, pool.size());
        List<Article> picked = new ArrayList<>(pool.subList(0, mainCount));
        Set<Long> pickedIds = picked.stream().map(Article::getId).collect(Collectors.toSet());
        Set<Long> exploreIds = new HashSet<>();
        if (exploreCount > 0 && pool.size() > mainCount) {
            List<Article> explorePool = pool.stream()
                    .filter(a -> !pickedIds.contains(a.getId()))
                    .filter(a -> !readIds.contains(a.getId()))
                    .filter(a -> cosines.getOrDefault(a.getId(), 0.0) < 0.2)
                    .sorted(Comparator.comparingDouble((Article a) -> {
                        double hotNorm = maxHot <= 0 ? 0
                                : Math.log1p(hotRaw(a)) / Math.log1p(maxHot);
                        return 0.6 * hotNorm + 0.4 * freshness(a.getCreatedAt(), now);
                    }).reversed())
                    .collect(Collectors.toList());
            for (Article a : explorePool) {
                if (picked.size() >= lim) {
                    break;
                }
                picked.add(a);
                pickedIds.add(a.getId());
                exploreIds.add(a.getId());
            }
            // 探索候选不足时用排名靠前者补齐
            for (Article a : pool) {
                if (picked.size() >= lim) {
                    break;
                }
                if (!pickedIds.contains(a.getId())) {
                    picked.add(a);
                    pickedIds.add(a.getId());
                }
            }
        }

        // ---- 理由与得分填充 ----
        Map<String, String> reasons = new LinkedHashMap<>();
        Map<String, Double> scoreMap = new LinkedHashMap<>();
        for (Article a : picked) {
            String reason = reasonFor(a, exploreIds, followedAuthors, profile,
                    tagsByArticle, categoryNames, cfScore, coldStart, now);
            double rounded = Math.round(scores.getOrDefault(a.getId(), 0.0) * 10000.0) / 10000.0;
            a.setScore(rounded);
            a.setReason(reason);
            reasons.put(String.valueOf(a.getId()), reason);
            scoreMap.put(String.valueOf(a.getId()), rounded);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("articles", picked);
        result.put("reasons", reasons);
        result.put("scores", scoreMap);
        return result;
    }

    private String reasonFor(Article a, Set<Long> exploreIds, Set<Long> followedAuthors,
                             Map<String, Double> profile, Map<Long, List<String>> tagsByArticle,
                             Map<Long, String> categoryNames, Map<Long, Double> cfScore,
                             boolean coldStart, LocalDateTime now) {
        if (exploreIds.contains(a.getId())) {
            return ageDays(a.getCreatedAt(), now) <= 7 ? "新文章探索" : "热门探索";
        }
        if (a.getAuthorId() != null && followedAuthors.contains(a.getAuthorId())) {
            return ageDays(a.getCreatedAt(), now) <= 14 ? "关注作者新作" : "来自你关注的作者";
        }
        String bestTag = null;
        double bestWeight = 0;
        for (String tag : tagsByArticle.getOrDefault(a.getId(), List.of())) {
            double w = profile.getOrDefault("tag:" + tag, 0.0);
            if (w > bestWeight) {
                bestWeight = w;
                bestTag = tag;
            }
        }
        if (bestTag != null) {
            return "与你喜欢的标签「" + bestTag + "」相关";
        }
        if (a.getCategoryId() != null && profile.containsKey("cat:" + a.getCategoryId())) {
            String name = categoryNames.get(a.getCategoryId());
            return name != null ? "你常看的分类「" + name + "」" : "你常看的分类";
        }
        if (cfScore.getOrDefault(a.getId(), 0.0) > 0) {
            return "与你兴趣相近的用户也喜欢";
        }
        if (coldStart && ageDays(a.getCreatedAt(), now) <= 3) {
            return "最新发布";
        }
        return "热门推荐";
    }

    /**
     * 轻量协同过滤：以共同点赞/收藏文章数算用户余弦相似度
     * sim = |交集| / sqrt(|我的| * |对方的|)，取 top20 邻居，
     * 其点赞（x1.0）/收藏（x1.2）的文章按 sim 累加得分。
     */
    private Map<Long, Double> collaborativeScores(Long userId, Set<Long> mine) {
        Map<Long, Double> result = new HashMap<>();
        if (mine.isEmpty()) {
            return result;
        }
        String placeholders = placeholders(mine.size());
        List<Object> args = new ArrayList<>();
        args.add(userId);
        args.addAll(mine);
        args.add(userId);
        args.addAll(mine);
        List<Map<String, Object>> overlapRows = safeRows(
                "SELECT user_id, article_id FROM article_likes WHERE user_id <> ? AND article_id IN ("
                        + placeholders + ") UNION ALL "
                        + "SELECT user_id, article_id FROM article_favorites WHERE user_id <> ? AND article_id IN ("
                        + placeholders + ")",
                args.toArray());
        Map<Long, Set<Long>> overlapByUser = new HashMap<>();
        for (Map<String, Object> row : overlapRows) {
            overlapByUser.computeIfAbsent(toLong(row.get("user_id")), k -> new HashSet<>())
                    .add(toLong(row.get("article_id")));
        }
        if (overlapByUser.isEmpty()) {
            return result;
        }
        Map<Long, Long> totals = new HashMap<>();
        for (Map<String, Object> row : safeRows(
                "SELECT user_id, COUNT(DISTINCT article_id) AS c FROM ("
                        + "SELECT user_id, article_id FROM article_likes UNION ALL "
                        + "SELECT user_id, article_id FROM article_favorites) t "
                        + "WHERE user_id IN (" + placeholders(overlapByUser.size()) + ") GROUP BY user_id",
                overlapByUser.keySet().toArray())) {
            totals.put(toLong(row.get("user_id")), toLong(row.get("c")));
        }
        Map<Long, Double> similarity = new HashMap<>();
        overlapByUser.forEach((other, common) -> {
            long total = totals.getOrDefault(other, (long) common.size());
            double sim = common.size() / Math.sqrt((double) mine.size() * Math.max(1, total));
            if (sim > 0) {
                similarity.put(other, sim);
            }
        });
        List<Long> neighbors = similarity.entrySet().stream()
                .sorted(Map.Entry.<Long, Double>comparingByValue().reversed())
                .limit(20)
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());
        if (neighbors.isEmpty()) {
            return result;
        }
        String neighborPlaceholders = placeholders(neighbors.size());
        for (Map<String, Object> row : safeRows(
                "SELECT user_id, article_id FROM article_likes WHERE user_id IN ("
                        + neighborPlaceholders + ")", neighbors.toArray())) {
            long aid = toLong(row.get("article_id"));
            if (!mine.contains(aid)) {
                result.merge(aid, similarity.getOrDefault(toLong(row.get("user_id")), 0.0), Double::sum);
            }
        }
        for (Map<String, Object> row : safeRows(
                "SELECT user_id, article_id FROM article_favorites WHERE user_id IN ("
                        + neighborPlaceholders + ")", neighbors.toArray())) {
            long aid = toLong(row.get("article_id"));
            if (!mine.contains(aid)) {
                result.merge(aid, similarity.getOrDefault(toLong(row.get("user_id")), 0.0) * 1.2, Double::sum);
            }
        }
        return result;
    }

    /** 候选文章向量（标签 1.0/个、分类 0.6）与画像向量的余弦相似度 */
    private double cosine(Map<String, Double> profile, double profileNorm,
                          Article a, Map<Long, List<String>> tagsByArticle) {
        if (profile.isEmpty() || profileNorm <= 0) {
            return 0;
        }
        List<String> tags = tagsByArticle.getOrDefault(a.getId(), List.of());
        double dot = 0;
        for (String tag : tags) {
            dot += profile.getOrDefault("tag:" + tag, 0.0);
        }
        double candNormSq = tags.size();
        if (a.getCategoryId() != null) {
            dot += profile.getOrDefault("cat:" + a.getCategoryId(), 0.0) * CATEGORY_WEIGHT;
            candNormSq += CATEGORY_WEIGHT * CATEGORY_WEIGHT;
        }
        if (candNormSq <= 0 || dot <= 0) {
            return 0;
        }
        return Math.min(1.0, dot / (profileNorm * Math.sqrt(candNormSq)));
    }

    private Map<Long, List<String>> loadTags(Set<Long> articleIds) {
        Map<Long, List<String>> map = new HashMap<>();
        if (articleIds.isEmpty()) {
            return map;
        }
        // 分批查询，避免 IN 列表过长
        List<Long> ids = new ArrayList<>(articleIds);
        for (int from = 0; from < ids.size(); from += 200) {
            List<Long> batch = ids.subList(from, Math.min(from + 200, ids.size()));
            for (Map<String, Object> row : safeRows(
                    "SELECT at.article_id AS article_id, t.name AS name FROM article_tags at "
                            + "JOIN tags t ON t.id = at.tag_id WHERE at.article_id IN ("
                            + placeholders(batch.size()) + ")",
                    batch.toArray())) {
                map.computeIfAbsent(toLong(row.get("article_id")), k -> new ArrayList<>())
                        .add(String.valueOf(row.get("name")));
            }
        }
        return map;
    }

    private double hotRaw(Article a) {
        return nz(a.getViewCount()) + nz(a.getLikeCount()) * 5.0 + nz(a.getCommentCount()) * 3.0;
    }

    /** 新鲜度：30 天半衰期衰减 */
    private double freshness(LocalDateTime createdAt, LocalDateTime now) {
        if (createdAt == null) {
            return 0.3;
        }
        return Math.exp(-Math.log(2) * ageDays(createdAt, now) / 30.0);
    }

    private double decay(LocalDateTime at, LocalDateTime now) {
        if (at == null) {
            return 1.0;
        }
        return Math.exp(-Math.log(2) * ageDays(at, now) / HALF_LIFE_DAYS);
    }

    private double ageDays(LocalDateTime at, LocalDateTime now) {
        if (at == null) {
            return 999;
        }
        return Math.max(0, Duration.between(at, now).toMinutes() / 1440.0);
    }

    // ---- 容错查询与类型转换（旧库缺表时推荐不 500） ----

    private List<Map<String, Object>> safeRows(String sql, Object... args) {
        try {
            // 列名统一小写，兼容 MySQL 与 H2（H2 默认返回大写列名）
            List<Map<String, Object>> rows = new ArrayList<>();
            for (Map<String, Object> row : jdbcTemplate.queryForList(sql, args)) {
                Map<String, Object> lower = new HashMap<>();
                row.forEach((k, v) -> lower.put(k.toLowerCase(), v));
                rows.add(lower);
            }
            return rows;
        } catch (Exception e) {
            return List.of();
        }
    }

    private String placeholders(int n) {
        return String.join(",", java.util.Collections.nCopies(Math.max(1, n), "?"));
    }

    private long toLong(Object v) {
        return v instanceof Number num ? num.longValue() : 0L;
    }

    private LocalDateTime toTime(Object v) {
        if (v instanceof Timestamp ts) {
            return ts.toLocalDateTime();
        }
        if (v instanceof LocalDateTime ldt) {
            return ldt;
        }
        if (v instanceof java.util.Date date) {
            return new Timestamp(date.getTime()).toLocalDateTime();
        }
        return null;
    }

    private int nz(Integer v) {
        return v == null ? 0 : v;
    }

    /**
     * 相关文章（v2.5.0 文末推荐）：同分类 + 共同标签打分，
     * 共同标签每个 +2、同分类 +1.5、热度微调；不足时补热门。排除自身。
     */
    public List<Article> relatedArticles(Article article, int limit) {
        int lim = Math.max(1, Math.min(limit, 12));
        Set<Long> myTagIds = new HashSet<>();
        for (Map<String, Object> row : safeRows(
                "SELECT tag_id FROM article_tags WHERE article_id = ?", article.getId())) {
            myTagIds.add(toLong(row.get("tag_id")));
        }
        Map<Long, Integer> sharedTags = new HashMap<>();
        if (!myTagIds.isEmpty()) {
            String ph = placeholders(myTagIds.size());
            List<Object> args = new ArrayList<>(myTagIds);
            args.add(article.getId());
            for (Map<String, Object> row : safeRows(
                    "SELECT article_id, COUNT(*) AS c FROM article_tags WHERE tag_id IN (" + ph
                            + ") AND article_id <> ? GROUP BY article_id",
                    args.toArray())) {
                sharedTags.put(toLong(row.get("article_id")),
                        (int) toLong(row.get("c")));
            }
        }
        LambdaQueryWrapper<Article> wrapper = new LambdaQueryWrapper<Article>()
                .select(Article::getId, Article::getTitle, Article::getSummary,
                        Article::getCategoryId, Article::getAuthorId, Article::getCoverImage,
                        Article::getViewCount, Article::getLikeCount, Article::getCommentCount,
                        Article::getStatus, Article::getCreatedAt, Article::getUpdatedAt)
                .eq(Article::getStatus, 1)
                .ne(Article::getId, article.getId())
                .orderByDesc(Article::getViewCount)
                .last("LIMIT 300");
        List<Article> pool = articleMapper.selectList(wrapper);
        pool.sort(Comparator.comparingDouble((Article a) -> {
            double score = sharedTags.getOrDefault(a.getId(), 0) * 2.0;
            if (article.getCategoryId() != null
                    && article.getCategoryId().equals(a.getCategoryId())) {
                score += 1.5;
            }
            if (article.getAuthorId() != null
                    && article.getAuthorId().equals(a.getAuthorId())) {
                score += 0.5;
            }
            return score + Math.log1p(hotRaw(a)) / 100.0;
        }).reversed());
        return new ArrayList<>(pool.subList(0, Math.min(lim, pool.size())));
    }
}
