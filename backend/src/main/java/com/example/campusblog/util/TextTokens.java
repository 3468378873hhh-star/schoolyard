package com.example.campusblog.util;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 本地轻量分词（无分词库）：中文连续片段切 2-gram（单字片段保留单字），
 * 英文/数字连续片段作为一个词。供 BM25 搜索与 TextRank 摘要共用。
 */
public final class TextTokens {

    private TextTokens() {
    }

    public static boolean isChinese(char c) {
        return c >= '一' && c <= '鿿';
    }

    /** 去 HTML 标签与常见实体，折叠空白 */
    public static String stripHtml(String html) {
        if (html == null) {
            return "";
        }
        return html.replaceAll("(?is)<script.*?</script>", " ")
                .replaceAll("(?is)<style.*?</style>", " ")
                .replaceAll("<[^>]+>", " ")
                .replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replaceAll("\\s+", " ")
                .trim();
    }

    /**
     * 分词：中文 2-gram + 英文单词（小写）。stopWords 非空时过滤命中词。
     * 例："校园生活 Vue3" -> [校园, 园生, 生活, vue3]
     */
    public static List<String> tokenize(String text, Set<String> stopWords) {
        List<String> tokens = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return tokens;
        }
        String lower = text.toLowerCase();
        int i = 0;
        int n = lower.length();
        while (i < n) {
            char c = lower.charAt(i);
            if (isChinese(c)) {
                int j = i;
                while (j < n && isChinese(lower.charAt(j))) {
                    j++;
                }
                if (j - i == 1) {
                    add(tokens, lower.substring(i, j), stopWords);
                } else {
                    for (int k = i; k + 2 <= j; k++) {
                        add(tokens, lower.substring(k, k + 2), stopWords);
                    }
                }
                i = j;
            } else if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')) {
                int j = i;
                while (j < n) {
                    char d = lower.charAt(j);
                    if ((d >= 'a' && d <= 'z') || (d >= '0' && d <= '9')) {
                        j++;
                    } else {
                        break;
                    }
                }
                add(tokens, lower.substring(i, j), stopWords);
                i = j;
            } else {
                i++;
            }
        }
        return tokens;
    }

    private static void add(List<String> tokens, String token, Set<String> stopWords) {
        if (stopWords == null || !stopWords.contains(token)) {
            tokens.add(token);
        }
    }

    /** 词频表（带权重：同一文本可按权重计入，如标题词频 x3） */
    public static void addTermFreq(Map<String, Double> tf, String text, double weight,
                                   Set<String> stopWords) {
        for (String token : tokenize(text, stopWords)) {
            tf.merge(token, weight, Double::sum);
        }
    }

    public static Map<String, Integer> termCounts(String text, Set<String> stopWords) {
        Map<String, Integer> counts = new HashMap<>();
        for (String token : tokenize(text, stopWords)) {
            counts.merge(token, 1, Integer::sum);
        }
        return counts;
    }
}
