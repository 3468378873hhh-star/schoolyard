package com.example.campusblog.service;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
* 本地智能文字优化引擎（v2.9.0）：文章/视频发布前的 AI 文字优化。
*
* <p>纯本地规则 + 词库处理，不调用外部服务。处理流水线：</p>
* <ol>
* <li>HTML 保护：正文含标签时只优化标签外文本，标签原样保留；</li>
* <li>标点与空格规范化：半角标点转全角（不误伤英文/数字/URL）、
* 重复标点合并、中英文间补空格、多余空白清理；</li>
* <li>口语化与冗余清理：语气词、重复词、冗余副词按风格处理；</li>
* <li>风格化表达替换：优美/简洁/活泼/正式四套词库，适度替换不过度堆砌，
* 同一词全文只替换前若干次，variant 轮换候选表达实现「再优化一版」；</li>
* <li>长句拆分：超长句在连接词/逗号处拆为短句，提升可读性；</li>
* <li>段落整理：单换行合并、超长段落按句意拆段、段首空格清理；</li>
* <li>标题润色：去冗余前缀/标点、口语词替换、按风格适度增强吸引力
* （不加夸张词、不标题党）；</li>
* <li>给出优化说明与开头/结尾写作建议（建议不自动写入正文）。</li>
* </ol>
*
* <p>原则：不改变原意、不丢信息——只做表达层处理，不增删事实性内容；
* 数字、专名、英文原样保留。超长文本按段分块处理，线性时间不卡死。</p>
*/
@Service
public class LocalTextPolishService implements TextPolishProvider {

    /** 单字段处理上限（字符），超出部分原样保留并在建议中提示 */
    static final int MAX_FIELD_CHARS = 20_000;

    // ================= 词库 =================

    /** 通用口语/冗余清理（所有风格）：语气词、口头禅、重复副词 */
    private static final Map<String, String> COMMON_CLEANUP = orderedMap(new String[][]{
        {"然后然后", "然后"}, {"就是说", ""}, {"那个那个", "那个"}, {"这个这个", "这个"},
        {"嗯嗯", ""}, {"啊啊啊", ""}, {"哈哈哈", "哈哈"}, {"呵呵呵", "呵呵"},
        {"非常非常", "非常"}, {"特别特别", "特别"}, {"真的真的", "真的"},
        {"很很", "很"}, {"的的", "的"}, {"了了", "了"}, {"是是", "是"},
        {"我觉得我觉得", "我觉得"}, {"其实其实", "其实"},
    });

    /** 优美文艺：平实词 → 更有画面感的表达（适度） */
    private static final Map<String, String[]> ELEGANT_WORDS = orderedArrayMap(new String[][]{
        {"好看", "赏心悦目", "令人心动"}, {"漂亮", "明艳动人", "清丽动人"},
        {"开心", "欢喜", "心生欢喜"}, {"高兴", "欣喜", "喜悦"},
        {"难过", "黯然", "心绪低落"}, {"安静", "静谧", "宁静"},
        {"热闹", "熙熙攘攘", "人声鼎沸"}, {"慢慢地", "缓缓地", "徐徐地"},
        {"慢慢", "缓缓", "徐徐"}, {"走走", "漫步", "徜徉"},
        {"看看", "凝望", "细看"}, {"想想", "回想", "思量"},
        {"记得", "铭记", "犹记"}, {"忘记", "淡忘", "忘却"},
        {"开始", "开启", "拉开序幕"}, {"结束", "落幕", "画上句号"},
        {"很多", "许多", "繁多"}, {"一点点", "些许", "点点滴滴"},
        {"一点", "些许", "几分"}, {"阳光", "暖阳", "日光"},
        {"晚上", "夜幕降临之时", "夜晚"}, {"早上", "清晨", "晨光初露时"},
        {"风景", "景致", "风光"}, {"心情", "心境"},
        {"喜欢", "钟情", "心仪"}, {"努力", "奋力", "孜孜以求"},
        {"坚持", "坚守", "持之以恒"}, {"重要", "至关重要", "举足轻重"},
        {"难忘", "刻骨铭心", "难以忘怀"}, {"美好", "美妙", "动人"},
        {"故事", "篇章", "往事"}, {"时光", "岁月", "光阴"},
        {"朋友", "挚友", "伙伴"}, {"大家", "众人", "我们"},
        {"觉得", "感到", "深感"}, {"真的很", "着实", "实在"},
        {"非常", "格外", "分外"}, {"特别", "尤为", "格外"},
    });

    /** 简洁流畅：冗长表达 → 精炼表达，删冗余修饰 */
    private static final Map<String, String[]> CONCISE_WORDS = orderedArrayMap(new String[][]{
        {"进行了一个", "做了个"}, {"进行了", ""}, {"做出了", "做出"},
        {"由于这个原因", "因此"}, {"因为这个原因", "因此"},
        {"在这种情况下", "此时"}, {"在这个时候", "此时"},
        {"我个人认为", "我认为"}, {"我个人觉得", "我觉得"},
        {"基本上", ""}, {"实际上", ""}, {"事实上", ""},
        {"可以说是", "可谓"}, {"总的来说", "总之"}, {"总而言之", "总之"},
        {"除此之外", "此外"}, {"与此同时", "同时"},
        {"非常非常", "非常"}, {"十分地", "十分"}, {"非常地", "非常"},
        {"慢慢地", "慢慢"}, {"渐渐地", "渐渐"}, {"静静地", "静静"},
        {"一个一个地", "逐个"}, {"一次又一次地", "反复"},
        {"许许多多", "许多"}, {"各种各样", "各种"},
        {"的事情", "的事"}, {"的时候", "时"}, {"的过程中", "中"},
        {"通过这种方式", "由此"}, {"为了能够", "为了"},
        {"需要去", "需要"}, {"想要去", "想去"}, {"开始去", "开始"},
        {"真的很", "很"}, {"实在是太", "太"}, {"真的是", "真是"},
    });

    /** 活泼生动：平实词 → 有活力、有互动感的表达 */
    private static final Map<String, String[]> LIVELY_WORDS = orderedArrayMap(new String[][]{
        {"很好吃", "超好吃", "好吃到停不下来"}, {"很厉害", "太强了", "强到离谱"}, {"很好", "超棒", "绝了"}, {"不错", "很赞", "超赞"},
        {"好看", "颜值拉满", "美到犯规"}, {"好吃", "好吃到停不下来", "香迷糊了"},
        {"开心", "开心到飞起", "快乐拉满"}, {"推荐", "强烈安利", "闭眼冲"},
        {"一定要", "千万要", "务必"}, {"快去", "赶紧冲", "快冲"},
        {"大家", "小伙伴们", "家人们"}, {"朋友们", "小伙伴们", "宝子们"},
        {"真的", "属实", "真心"}, {"非常", "超级", "巨"},
        {"特别", "格外", "尤其"}, {"喜欢", "超爱", "爱惨了"},
        {"惊讶", "惊呆了", "直接愣住"}, {"厉害", "太强了", "绝绝子"},
        {"有趣", "超有意思", "好玩到爆"}, {"热闹", "热闹非凡", "氛围拉满"},
        {"便宜", "性价比超高", "超划算"}, {"方便", "超方便", "省心"},
        {"快来", "快来快来", "速来"},
        {"试试", "试一试", "冲一波"},
    });

    /** 正式规范：口语词 → 书面语 */
    private static final Map<String, String[]> FORMAL_WORDS = orderedArrayMap(new String[][]{
        {"搞定", "完成"}, {"搞", "开展"}, {"弄", "处理"},
        {"咋", "如何"}, {"啥", "什么"}, {"为啥", "为何"},
        {"挺好的", "较为理想"}, {"挺好", "较好"}, {"不错", "良好"},
        {"很多", "诸多"}, {"好多", "许多"}, {"一大堆", "大量"},
        {"大家", "各位"}, {"咱们", "我们"}, {"我觉得", "笔者认为"},
        {"我认为", "笔者认为"}, {"说实话", "坦率而言"},
        {"总的来说", "综上所述"}, {"总而言之", "综上所述"},
        {"所以说", "因此"}, {"这样的话", "如此一来"},
        {"比如说", "例如"}, {"比如", "例如"}, {"像是", "例如"},
        {"差不多", "大致"}, {"大概", "大约"}, {"可能", "或许"},
        {"一定要", "务必"}, {"千万别", "切勿"}, {"不要", "请勿"},
        {"快点", "尽快"}, {"赶紧", "及时"}, {"马上", "立即"},
        {"问问", "咨询"}, {"想想", "思考"},
        {"事情", "事项"}, {"帮忙", "协助"}, {"谢谢", "感谢"}, {"不好意思", "深感歉意"},
    });

    /** 标题冗余前缀（润色时去除） */
    private static final String[] TITLE_PREFIXES = {
        "关于", "浅谈", "浅析", "谈谈", "说说", "聊聊", "记一次", "记录一下",
        "分享一下", "我的", "一次", "【分享】", "[分享]", "【原创】", "[原创]"
    };

    private static Map<String, String> orderedMap(String[][] pairs) {
        Map<String, String> map = new LinkedHashMap<>();
        for (String[] p: pairs) {
            map.put(p[0], p[1]);
        }
        return map;
    }

    private static Map<String, String[]> orderedArrayMap(String[][] entries) {
        Map<String, String[]> map = new LinkedHashMap<>();
        for (String[] e: entries) {
            String[] values = new String[e.length - 1];
            System.arraycopy(e, 1, values, 0, values.length);
            map.put(e[0], values);
        }
        return map;
    }

    // ================= 入口 =================

    @Override
    public Result polish(Request request) {
        Style style = request.style() == null? Style.ELEGANT: request.style();
        int variant = Math.max(0, request.variant());
        Set<String> changes = new LinkedHashSet<>();
        List<String> suggestions = new ArrayList<>();

        String title = polishTitle(blankToEmpty(request.title()), style, variant, changes);
        String summary = polishBody(blankToEmpty(request.summary()), style, variant, changes, true);
        String content = polishBody(blankToEmpty(request.content()), style, variant, changes, false);

        addSuggestions(blankToEmpty(request.title()), blankToEmpty(request.content()),
        title, content, style, suggestions);
        if (changes.isEmpty()) {
            changes.add("原文已较为规范，仅做了标点与空格的细微整理");
        }
        return new Result(title, summary, content,
        new ArrayList<>(changes), suggestions, "local");
    }

    private static String blankToEmpty(String s) {
        return s == null? "": s;
    }

    // ================= 标题润色 =================

    private String polishTitle(String raw, Style style, int variant, Set<String> changes) {
        String title = raw.trim();
        if (title.isEmpty()) {
            return "";
        }
        String original = title;
        // 去冗余前缀（保留语义核心）
        boolean stripped = true;
        while (stripped) {
            stripped = false;
            for (String prefix : TITLE_PREFIXES) {
                if (title.startsWith(prefix) && title.length() > prefix.length() + 2) {
                    // 「我的」只在后接普通名词时去除，避免改掉「我的祖国」类标题的情感
                    if ("我的".equals(prefix) && title.length() <= 6) {
                        continue;
                    }
                    title = title.substring(prefix.length()).trim();
                    changes.add("标题去除冗余前缀");
                    stripped = true;
                    break;
                }
            }
        }
        // 去首尾标点与多余符号
        title = title.replaceAll("^[\\s《》\"'“”‘’\\[\\]·—-]+", "")
        .replaceAll("[\\s。．.！!？?~～…]+$", "")
        .replaceAll("[!！]{2,}", "！")
        .replaceAll("[?？]{2,}", "？")
        .trim();
        title = normalizePunctuation(title, changes);
        title = applyWordBank(title, style, variant, changes, 1);
        title = cleanupColloquial(title, style, changes);

        // 按风格适度增强吸引力：仅当标题偏短且无标点结构时补一个分句，不标题党
        if (style == Style.LIVELY && title.length() <= 10 &&!title.contains("！")
        &&!title.contains("？") &&!title.contains("，")) {
            title = title + (variant % 2 == 0? "，快来看看吧": "，别错过啦");
            changes.add("标题增加互动感");
        } else if (style == Style.ELEGANT && title.length() <= 8
        &&!title.contains("，") &&!title.contains("：")) {
            // 文艺风短标题不强行加词，保持留白；仅在建议中提示
        }
        if (title.length() > 60) {
            changes.add("标题偏长，建议控制在 30 字以内更易传播");
        }
        if (!title.equals(original) && changes.stream().noneMatch(c -> c.startsWith("标题"))) {
            changes.add("标题润色");
        }
        return title;
    }

    // ================= 正文/摘要优化 =================

    /**
    * 正文优化：含 HTML 时逐段处理标签外文本；纯文本按段落处理。
    * shortText=true（摘要/简介）时不拆段、不加段首整理之外的结构变化。
    */
    private String polishBody(String raw, Style style, int variant,
    Set<String> changes, boolean shortText) {
        String text = raw.trim();
        if (text.isEmpty()) {
            return "";
        }
        boolean truncated = text.length() > MAX_FIELD_CHARS;
        String head = truncated? text.substring(0, MAX_FIELD_CHARS): text;
        String tail = truncated? text.substring(MAX_FIELD_CHARS): "";

        String result;
        if (containsHtml(head)) {
            result = polishHtml(head, style, variant, changes);
        } else {
            result = polishPlain(head, style, variant, changes, shortText);
        }
        if (truncated) {
            changes.add("文本较长，已优化前 " + MAX_FIELD_CHARS + " 字，其余保持原样");
            result = result + tail;
        }
        return result;
    }

    private static boolean containsHtml(String text) {
        return Pattern.compile("<[a-zA-Z][^>]*>").matcher(text).find();
    }

    /** HTML 正文：标签原样保留，只优化标签之间的文本节点 */
    private String polishHtml(String html, Style style, int variant, Set<String> changes) {
        StringBuilder out = new StringBuilder(html.length());
        Matcher m = Pattern.compile("<[^>]+>").matcher(html);
        int last = 0;
        while (m.find()) {
            String segment = html.substring(last, m.start());
            out.append(polishSentenceFlow(segment, style, variant, changes));
            out.append(m.group());
            last = m.end();
        }
        out.append(polishSentenceFlow(html.substring(last), style, variant, changes));
        return out.toString();
    }

    /** 纯文本：段落拆分整理 + 逐段优化 + 超长段落拆段 */
    private String polishPlain(String text, Style style, int variant,
    Set<String> changes, boolean shortText) {
        // 统一换行；单换行视为软换行合并（中文写作习惯），双换行分段
        String normalized = text.replace("\r\n", "\n").replace('\r', '\n');
        String[] rawParagraphs = normalized.split("\n\\s*\n");
        List<String> paragraphs = new ArrayList<>();
        for (String rawPara: rawParagraphs) {
            String para = rawPara.replace('\n', ' ').trim();
            para = para.replaceAll("^[\\s　]+", ""); // 段首空格/全角空格
            if (para.isEmpty()) {
                continue;
            }
            para = polishSentenceFlow(para, style, variant, changes);
            if (!shortText && para.length() > 320) {
                // 超长段落按句子拆成两段，避免大段文字压迫阅读
                List<String> split = splitLongParagraph(para);
                if (split.size() > 1) {
                    changes.add("超长段落已拆分，阅读更轻盈");
                }
                paragraphs.addAll(split);
            } else {
                paragraphs.add(para);
            }
        }
        if (rawParagraphs.length!= paragraphs.size() &&!shortText) {
            changes.add("段落结构整理");
        }
        return String.join("\n\n", paragraphs);
    }

    private List<String> splitLongParagraph(String para) {
        List<String> sentences = splitSentences(para);
        if (sentences.size() < 4) {
            return List.of(para);
        }
        int mid = sentences.size() / 2;
        String first = String.join("", sentences.subList(0, mid));
        String second = String.join("", sentences.subList(mid, sentences.size()));
        if (first.length() < 60 || second.length() < 60) {
            return List.of(para);
        }
        return List.of(first, second);
    }

    /** 句流优化：标点规范化 → 口语清理 → 风格词库 → 长句拆分 → 句末标点补全 */
    private String polishSentenceFlow(String text, Style style, int variant, Set<String> changes) {
        if (text == null || text.isBlank()) {
            return text == null? "": text;
        }
        String leading = text.startsWith(" ") || text.startsWith("　")? " ": "";
        String trailing = text.endsWith(" ")? " ": "";
        String s = text.trim();
        s = normalizePunctuation(s, changes);
        s = cleanupColloquial(s, style, changes);
        s = applyWordBank(s, style, variant, changes, 2);
        s = splitLongSentences(s, style, changes);
        s = ensureSentenceEnding(s, style);
        return leading + s + trailing;
    }

    // ================= 标点与空格规范化 =================

    private static final Pattern URL_OR_EMAIL =
    Pattern.compile("(https?://\\S+|www\\.\\S+|[\\w.+-]+@[\\w-]+\\.[\\w.]+)");

    /**
    * 标点规范化：保护 URL/邮箱后，半角标点在中文语境转全角，
    * 重复标点合并，中英文/数字间补空格，多余空白清理。
    */
    private String normalizePunctuation(String s, Set<String> changes) {
        String before = s;
        // 保护 URL / 邮箱，避免把其中的标点改成全角
        List<String> protectedParts = new ArrayList<>();
        Matcher pm = URL_OR_EMAIL.matcher(s);
        StringBuffer buf = new StringBuffer();
        while (pm.find()) {
            protectedParts.add(pm.group());
            pm.appendReplacement(buf, "\uE000" + (protectedParts.size() - 1) + "\uE001");
        }
        pm.appendTail(buf);
        s = buf.toString();

        // 省略号与破折号规范
        s = s.replaceAll("\\.{3,}", "……").replaceAll("…{3,}", "……")
        .replaceAll("-{2,}", "——");
        // 中文语境半角标点转全角：标点前后含汉字时转换
        s = replaceHalfWidth(s, ',', '，');
        s = replaceHalfWidth(s, ';', '；');
        s = replaceHalfWidth(s, ':', '：');
        s = replaceHalfWidth(s, '?', '？');
        s = replaceHalfWidth(s, '!', '！');
        s = replaceHalfWidth(s, '(', '（');
        s = replaceHalfWidth(s, ')', '）');
        // 句号：汉字后的半角点转句号（小数/英文缩写不受影响，前后均为数字/字母时不转）
        s = s.replaceAll("(?<=[\\u4e00-\\u9fff])\\.(?![0-9])", "。");
        // 重复标点合并
        s = s.replaceAll("([，。！？；：、])\\1+", "$1")
        .replaceAll("！？|？！", "？！")
        .replaceAll("([！？]){3,}", "$1");
        // 标点前多余空格、标点后多余空格（中文标点后不留空格）
        s = s.replaceAll("\\s+([，。！？；：、）】》”’])", "$1")
        .replaceAll("([，。！？；：、（【《“‘])\\s+", "$1");
        // 中英文/数字之间补空格（盘古之白），提升可读性
        s = s.replaceAll("(?<=[\\u4e00-\\u9fff])(?=[A-Za-z0-9])", " ")
        .replaceAll("(?<=[A-Za-z0-9])(?=[\\u4e00-\\u9fff])", " ");
        // 连续空格合并（保留单个）
        s = s.replaceAll("[ \\t　]{2,}", " ");

        // 还原受保护片段
        for (int i = 0; i < protectedParts.size(); i++) {
            s = s.replace("\uE000" + i + "\uE001", protectedParts.get(i));
        }
        if (!s.equals(before)) {
            changes.add("标点与空格规范化");
        }
        return s;
    }

    private static String replaceHalfWidth(String s, char half, char full) {
        // 仅当标点邻近汉字时转换，避免误伤英文句子与代码片段
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == half && (isHan(neighbor(s, i - 1)) || isHan(neighbor(s, i + 1)))) {
                out.append(full);
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    private static char neighbor(String s, int idx) {
        return idx < 0 || idx >= s.length()? '\0': s.charAt(idx);
    }

    private static boolean isHan(char c) {
        return c >= '\u4e00' && c <= '\u9fff';
    }

    // ================= 口语清理与风格词库 =================

    private String cleanupColloquial(String s, Style style, Set<String> changes) {
        String before = s;
        for (Map.Entry<String, String> e: COMMON_CLEANUP.entrySet()) {
            s = s.replace(e.getKey(), e.getValue());
        }
        // 句首语气词（嗯/啊/哦/呃 + 标点）去除；活泼风保留语气感
        if (style!= Style.LIVELY) {
            s = s.replaceAll("(^|[。！？；])\\s*[嗯呃哦啊]+[，、]\\s*", "$1");
        }
        // 连续重复的双字词（如「开心开心」）在非活泼风合并；叠词本身（看看/慢慢）保留
        if (style != Style.LIVELY) {
            s = s.replaceAll("([\\u4e00-\\u9fff]{2})\\1", "$1");
        }
        if (!s.equals(before)) {
            changes.add("口语化与重复表达清理");
        }
        return s;
    }

    /**
    * 风格词库替换：长词优先；同一词最多替换 maxPerWord 次，避免全文堆砌；
    * variant 轮换候选表达，「再优化一版」得到不同措辞。
    */
    private String applyWordBank(String s, Style style, int variant,
    Set<String> changes, int maxPerWord) {
        Map<String, String[]> bank = switch (style) {
            case ELEGANT -> ELEGANT_WORDS;
            case CONCISE -> CONCISE_WORDS;
            case LIVELY -> LIVELY_WORDS;
            case FORMAL -> FORMAL_WORDS;
        };
        List<String> keys = new ArrayList<>(bank.keySet());
        keys.sort((a, b) -> Integer.compare(b.length(), a.length()));
        boolean replaced = false;
        List<String> inserted = new ArrayList<>();
        for (String key: keys) {
            String[] candidates = bank.get(key);
            String replacement = candidates[Math.floorMod(variant, candidates.length)];
            if (replacement.equals(key)) {
                continue;
            }
            int count = 0;
            int idx = 0;
            StringBuilder out = null;
            while (count < maxPerWord && (idx = s.indexOf(key, idx)) >= 0) {
                if (out == null) {
                    out = new StringBuilder();
                }
                inserted.add(replacement);
                out.append(s, 0, idx).append("\uE002").append(inserted.size() - 1).append("\uE003");
                s = s.substring(idx + key.length());
                idx = 0;
                count++;
            }
            if (out!= null) {
                out.append(s);
                s = out.toString();
                replaced = true;
            }
        }
        for (int i = 0; i < inserted.size(); i++) {
            s = s.replace("\uE002" + i + "\uE003", inserted.get(i));
        }
        if (replaced) {
            changes.add(switch (style) {
                case ELEGANT -> "优美表达润色";
                case CONCISE -> "冗余表达精简";
                case LIVELY -> "活泼表达增强";
                case FORMAL -> "口语转书面表达";
            });
        }
        return s;
    }

    // ================= 长句拆分与句末补全 =================

    private static final Pattern SENTENCE_SPLIT = Pattern.compile("(?<=[。！？；…])");

    static List<String> splitSentences(String text) {
        List<String> sentences = new ArrayList<>();
        for (String part: SENTENCE_SPLIT.split(text)) {
            if (!part.isBlank()) {
                sentences.add(part.trim());
            }
        }
        return sentences;
    }

    /**
    * 长句拆分：单句超过约 60 字时，在「，但是/，而且/，然后/，所以」等
    * 连接处或中部逗号处拆为两句；简洁风阈值更低。
    */
    private String splitLongSentences(String s, Style style, Set<String> changes) {
        int threshold = style == Style.CONCISE? 48: 64;
        List<String> sentences = splitSentences(s);
        if (sentences.isEmpty()) {
            return s;
        }
        StringBuilder out = new StringBuilder();
        boolean splitAny = false;
        for (String sentence: sentences) {
            if (sentence.length() > threshold) {
                String split = trySplitSentence(sentence);
                if (split!= null) {
                    out.append(split);
                    splitAny = true;
                    continue;
                }
            }
            out.append(sentence);
        }
        if (splitAny) {
            changes.add("长句拆分，节奏更明快");
        }
        return out.toString();
    }

    private String trySplitSentence(String sentence) {
        String[] connectors = {"，但是", "，然而", "，而且", "，并且", "，然后", "，所以",
            "，因此", "，于是", "，不过", "，同时", "，接着", "，后来"};
        int best = -1;
        for (String conn: connectors) {
            int idx = sentence.indexOf(conn, sentence.length() / 4);
            if (idx > 8 && idx < sentence.length() - 8) {
                best = idx;
                break;
            }
        }
        if (best < 0) {
            // 退而求其次：在中部附近的逗号处拆
            int mid = sentence.length() / 2;
            int left = sentence.lastIndexOf('，', mid);
            int right = sentence.indexOf('，', mid);
            best = left > 10? left: (right > 0 && right < sentence.length() - 10? right: -1);
        }
        if (best < 0) {
            return null;
        }
        String first = sentence.substring(0, best).trim();
        String second = sentence.substring(best + 1).trim(); // 去掉连接逗号
        if (first.length() < 8 || second.length() < 8) {
            return null;
        }
        if (!first.endsWith("。") &&!first.endsWith("！") &&!first.endsWith("？")) {
            first = first + "。";
        }
        // 第二句首字保持原样（连接词本身承接语义）
        return first + second;
    }

    /** 句末标点补全：以汉字/字母/数字结尾的完整段落补句号（活泼风补感叹号需谨慎，仅补句号） */
    private String ensureSentenceEnding(String s, Style style) {
        String t = s.trim();
        if (t.length() < 6) {
            return s;
        }
        char last = t.charAt(t.length() - 1);
        if (isHan(last) || Character.isLetterOrDigit(last)) {
            return t + "。";
        }
        return s;
    }

    // ================= 写作建议 =================

    private void addSuggestions(String rawTitle, String rawContent,
    String title, String content,
    Style style, List<String> suggestions) {
        String body = rawContent == null? "": rawContent.replaceAll("<[^>]+>", "").trim();
        if (!body.isEmpty() && body.length() < 60) {
            suggestions.add("正文较短，可以补充一个具体细节或场景，内容会更丰满");
        }
        if (body.length() >= 60) {
            String firstSentence = splitSentences(body).stream().findFirst().orElse("");
            if (firstSentence.length() > 50) {
                suggestions.add("开头第一句偏长，可尝试用一句短句点题，再展开叙述");
            } else if (style == Style.ELEGANT &&!firstSentence.contains("，")) {
                suggestions.add("开头可尝试以景入情或以一句感慨起笔，文艺感会更足");
            }
            String lastSentence = splitSentences(body).stream()
            .reduce((a, b) -> b).orElse("");
            if (lastSentence.length() > 60) {
                suggestions.add("结尾句偏长，收束成一句有余味的短句效果更好");
            }
        }
        if (rawTitle!= null && rawTitle.trim().length() > 30) {
            suggestions.add("标题超过 30 字，缩短后在列表页展示更完整");
        }
        if (title!= null &&!title.isEmpty() && title.length() < 5) {
            suggestions.add("标题偏短，可补上主题或场景词，方便读者一眼看懂");
        }
        if (suggestions.size() > 3) {
            suggestions.subList(3, suggestions.size()).clear();
        }
    }
}
