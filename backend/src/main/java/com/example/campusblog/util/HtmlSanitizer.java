package com.example.campusblog.util;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 存储型 XSS 防护（v2.5.0）：自实现白名单 HTML 净化，不引入新依赖。
 *
 * <p>策略：只保留排版类标签（段落/标题/列表/引用/代码/表格/链接/图片），
 * 属性只保留 a[href,title]、img[src,alt,title] 且 URL 协议限 http/https/相对路径；
 * script/style/iframe/object/embed/form 等危险标签连同内容整体移除，
 * 其余未知标签只剥标签保留文本；所有 on* 事件属性、style 属性一律丢弃。
 * 前端渲染时另有 DOM 白名单净化覆盖存量数据，前后端双层防护。</p>
 */
public final class HtmlSanitizer {

    private HtmlSanitizer() {
    }

    private static final Set<String> ALLOWED_TAGS = Set.of(
            "p", "br", "strong", "b", "em", "i", "u", "s", "del", "ins",
            "ul", "ol", "li", "blockquote", "code", "pre",
            "h1", "h2", "h3", "h4", "h5", "h6",
            "a", "img", "span", "div", "hr",
            "table", "thead", "tbody", "tr", "th", "td", "caption");
    /** 连同内容一起移除的危险标签 */
    private static final Set<String> DROP_WITH_CONTENT = Set.of(
            "script", "style", "iframe", "object", "embed", "form", "input",
            "button", "textarea", "select", "option", "svg", "math", "link",
            "meta", "title", "head", "noscript", "template", "video", "audio",
            "source", "canvas", "details", "summary");
    private static final Set<String> VOID_TAGS = Set.of("br", "hr", "img");

    private static final Pattern TAG = Pattern.compile(
            "<\\s*(/?)\\s*([a-zA-Z][a-zA-Z0-9]*)((?:\\s+[^<>]*?)?)\\s*(/?)>");
    private static final Pattern ATTR = Pattern.compile(
            "([a-zA-Z][a-zA-Z0-9_-]*)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s\"'>]+))");
    private static final Pattern COMMENT = Pattern.compile("<!--[\\s\\S]*?-->");

    /** 净化富文本（文章正文）：白名单标签/属性，危险内容移除 */
    public static String sanitize(String html) {
        if (html == null || html.isBlank()) {
            return html;
        }
        String input = COMMENT.matcher(html).replaceAll("");
        StringBuilder out = new StringBuilder(input.length());
        Matcher m = TAG.matcher(input);
        int pos = 0;
        String dropping = null; // 正在丢弃内容的危险标签名
        int dropDepth = 0;
        while (m.find()) {
            String text = input.substring(pos, m.start());
            if (dropping == null) {
                out.append(escapeText(text));
            }
            pos = m.end();
            boolean closing = "/".equals(m.group(1));
            String tag = m.group(2).toLowerCase(Locale.ROOT);
            boolean selfClosing = "/".equals(m.group(4)) || VOID_TAGS.contains(tag);

            if (dropping != null) {
                if (tag.equals(dropping)) {
                    if (closing) {
                        if (--dropDepth <= 0) {
                            dropping = null;
                        }
                    } else if (!selfClosing) {
                        dropDepth++;
                    }
                }
                continue;
            }
            if (DROP_WITH_CONTENT.contains(tag)) {
                if (!closing && !selfClosing) {
                    dropping = tag;
                    dropDepth = 1;
                }
                continue;
            }
            if (!ALLOWED_TAGS.contains(tag)) {
                continue; // 未知标签：剥标签，文本保留
            }
            if (closing) {
                if (!VOID_TAGS.contains(tag)) {
                    out.append("</").append(tag).append('>');
                }
                continue;
            }
            out.append('<').append(tag);
            out.append(safeAttrs(tag, m.group(3)));
            out.append('>');
        }
        if (dropping == null && pos < input.length()) {
            out.append(escapeText(input.substring(pos)));
        }
        return out.toString();
    }

    /** 纯文本净化（评论等）：剥掉全部标签，只保留文本 */
    public static String stripTags(String text) {
        if (text == null) {
            return null;
        }
        String noComment = COMMENT.matcher(text).replaceAll("");
        // 危险标签连内容移除，避免 script 文本残留
        String cleaned = sanitize(noComment);
        return cleaned.replaceAll("<[^>]+>", "").trim();
    }

    private static String safeAttrs(String tag, String rawAttrs) {
        if (rawAttrs == null || rawAttrs.isBlank()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        Matcher am = ATTR.matcher(rawAttrs);
        while (am.find()) {
            String name = am.group(1).toLowerCase(Locale.ROOT);
            String value = am.group(2) != null ? am.group(2)
                    : am.group(3) != null ? am.group(3) : am.group(4);
            if (value == null) {
                continue;
            }
            boolean allowed = switch (tag) {
                case "a" -> name.equals("href") || name.equals("title");
                case "img" -> name.equals("src") || name.equals("alt") || name.equals("title");
                default -> false;
            };
            if (!allowed) {
                continue;
            }
            if ((name.equals("href") || name.equals("src")) && !isSafeUrl(value)) {
                continue;
            }
            sb.append(' ').append(name).append("=\"")
                    .append(escapeAttr(decodeEntities(value.trim()))).append('"');
            if (tag.equals("a") && name.equals("href")) {
                sb.append(" rel=\"noopener noreferrer\"");
            }
            if (tag.equals("img") && name.equals("src")) {
                sb.append(" loading=\"lazy\" decoding=\"async\"");
            }
        }
        return sb.toString();
    }

    /** URL 协议白名单：http/https/相对路径/锚点；拒绝 javascript:/data:/vbscript: 等 */
    static boolean isSafeUrl(String url) {
        if (url == null) {
            return false;
        }
        String u = decodeEntities(url).trim().replaceAll("[\\u0000-\\u0020]", "");
        if (u.isEmpty()) {
            return false;
        }
        String lower = u.toLowerCase(Locale.ROOT);
        if (lower.startsWith("http://") || lower.startsWith("https://")
                || u.startsWith("/") || u.startsWith("#") || u.startsWith("./")
                || u.startsWith("../")) {
            return true;
        }
        // 无协议的相对路径（不含冒号）允许；其余带协议一律拒绝
        return !u.contains(":");
    }

    private static String decodeEntities(String s) {
        return s.replace("&amp;", "&").replace("&quot;", "\"")
                .replace("&#39;", "'").replace("&lt;", "<").replace("&gt;", ">");
    }

    /** 文本节点转义：先还原常见实体再统一转义，避免双重转义种子内容 */
    private static String escapeText(String s) {
        return decodeEntities(s)
                .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String escapeAttr(String s) {
        return s.replace("&", "&amp;").replace("\"", "&quot;")
                .replace("<", "&lt;").replace(">", "&gt;");
    }
}
