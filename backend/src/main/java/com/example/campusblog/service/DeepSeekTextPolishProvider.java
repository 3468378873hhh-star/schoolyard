package com.example.campusblog.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * DeepSeek 大模型文字优化（v2.9.1，用户 2026-12-29 决定直接接入 AI）。
 *
 * <p>调用 DeepSeek 官方 OpenAI 兼容接口 POST {baseUrl}/chat/completions。
 * 配置全部走环境变量，密钥绝不写进代码/仓库：</p>
 * <ul>
 *   <li>DEEPSEEK_API_KEY：必填才启用；未配置时自动降级本地引擎；</li>
 *   <li>DEEPSEEK_MODEL：默认 deepseek-chat；</li>
 *   <li>DEEPSEEK_BASE_URL：默认 https://api.deepseek.com。</li>
 * </ul>
 *
 * <p>降级策略：无密钥 / 文本过长 / 超时 / HTTP 非 200（含限额 402、限流 429）/
 * 响应解析失败 / 结果字段缺失时，自动改用 {@link LocalTextPolishService}，
 * 用户无感；响应 provider 字段区分来源（deepseek / local），日志记录降级原因
 * （不记录密钥与正文）。</p>
 */
@Service
@Primary
public class DeepSeekTextPolishProvider implements TextPolishProvider {

    private static final Logger log = LoggerFactory.getLogger(DeepSeekTextPolishProvider.class);

    /** 单次送大模型的总字符上限，超出降级本地引擎（本地可分段处理超长文） */
    static final int MAX_AI_CHARS = 20_000;
    /** 大模型请求超时（秒）；前端超时 150s，覆盖冷启动 + 本超时 */
    static final int TIMEOUT_SECONDS = 60;

    private final LocalTextPolishService localFallback;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final String apiKey;
    private final String model;
    private final String baseUrl;

    // 多构造器时 Spring 无法自动选注入构造器（v3.0.6 修复：此前无 @Autowired，
    // Spring 回退找无参构造器失败，启动崩溃致后端多版部署未转正）
    @Autowired
    public DeepSeekTextPolishProvider(LocalTextPolishService localFallback,
                                      ObjectMapper objectMapper,
                                      @Value("${DEEPSEEK_API_KEY:}") String apiKey,
                                      @Value("${DEEPSEEK_MODEL:deepseek-chat}") String model,
                                      @Value("${DEEPSEEK_BASE_URL:https://api.deepseek.com}") String baseUrl) {
        this.localFallback = localFallback;
        this.objectMapper = objectMapper;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model == null || model.isBlank() ? "deepseek-chat" : model.trim();
        String base = baseUrl == null || baseUrl.isBlank() ? "https://api.deepseek.com" : baseUrl.trim();
        this.baseUrl = base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        log.info("AI 文字优化 provider: {}（模型 {}）",
                this.apiKey.isEmpty() ? "本地引擎（未配置 DEEPSEEK_API_KEY）" : "DeepSeek", this.model);
    }

    /** 测试用构造：注入自定义 HttpClient（如指向本地 mock 服务） */
    DeepSeekTextPolishProvider(LocalTextPolishService localFallback, ObjectMapper objectMapper,
                               HttpClient httpClient, String apiKey, String model, String baseUrl) {
        this.localFallback = localFallback;
        this.objectMapper = objectMapper;
        this.httpClient = httpClient;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model;
        this.baseUrl = baseUrl;
    }

    @Override
    public Result polish(Request request) {
        if (apiKey.isEmpty()) {
            return localFallback.polish(request);
        }
        int total = len(request.title()) + len(request.summary()) + len(request.content());
        if (total > MAX_AI_CHARS) {
            log.info("文字优化降级本地引擎：总长 {} 超过大模型单次上限 {}", total, MAX_AI_CHARS);
            return localFallback.polish(request);
        }
        try {
            String payload = buildPayload(request);
            HttpRequest httpRequest = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/chat/completions"))
                    .timeout(Duration.ofSeconds(TIMEOUT_SECONDS))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(payload, StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> response =
                    httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200) {
                log.warn("文字优化降级本地引擎：DeepSeek 返回 HTTP {}", response.statusCode());
                return localFallback.polish(request);
            }
            Result result = parseResult(response.body(), request);
            if (result == null) {
                log.warn("文字优化降级本地引擎：DeepSeek 响应解析失败或字段缺失");
                return localFallback.polish(request);
            }
            return result;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("文字优化降级本地引擎：请求被中断");
            return localFallback.polish(request);
        } catch (Exception e) {
            log.warn("文字优化降级本地引擎：{}", e.getClass().getSimpleName());
            return localFallback.polish(request);
        }
    }

    /** 构造 OpenAI 兼容请求体（response_format 要求严格 JSON 输出） */
    String buildPayload(Request request) throws Exception {
        ObjectNode root = objectMapper.createObjectNode();
        root.put("model", model);
        root.put("temperature", request.variant() > 0 ? 1.1 : 0.8);
        root.put("stream", false);
        root.putObject("response_format").put("type", "json_object");
        ArrayNode messages = root.putArray("messages");
        messages.addObject().put("role", "system").put("content", systemPrompt(request.style()));
        messages.addObject().put("role", "user").put("content", userPrompt(request));
        return objectMapper.writeValueAsString(root);
    }

    static String systemPrompt(Style style) {
        String styleGuide = switch (style) {
            case ELEGANT -> "优美文艺：意象化表达、句式舒展、适度文采，让文字有画面感，但不堆砌辞藻、不矫情。";
            case CONCISE -> "简洁流畅：去冗余、短句为主、信息密度高，读起来利落。";
            case LIVELY -> "活泼生动：口语活力、感叹与互动感，适合视频与动态，但不过分夸张。";
            case FORMAL -> "正式规范：书面语、条理化连接词，适合通知与学术分享。";
        };
        return "你是校园博客的文字润色助手。风格要求：" + styleGuide + "\n"
                + "硬性规则：1）不改变原意、不丢信息、不编造原文没有的事实、数字、专名；"
                + "2）标题润色不标题党、不夸大；"
                + "3）正文若含 HTML 标签，只润色标签内的文字，完整保留标签结构与属性；"
                + "4）原文为空的字段输出空字符串，不要自行补写；"
                + "5）只输出一个 JSON 对象，不要输出任何解释文字或代码块标记。"
                + "JSON 字段：title（优化后标题）、summary（优化后摘要/简介）、"
                + "content（优化后正文）、changes（字符串数组，简述做了哪些优化，2-5 条）、"
                + "suggestions（字符串数组，开头/结尾等写作建议，0-3 条，仅建议）。";
    }

    String userPrompt(Request request) throws Exception {
        ObjectNode input = objectMapper.createObjectNode();
        input.put("title", nullToEmpty(request.title()));
        input.put("summary", nullToEmpty(request.summary()));
        input.put("content", nullToEmpty(request.content()));
        String variantHint = request.variant() > 0
                ? "（这是第 " + (request.variant() + 1) + " 版，请换一种措辞与句式，不要与常见改法雷同）"
                : "";
        return "请按系统提示的风格优化下面 JSON 中的文字" + variantHint
                + "，并以相同字段的 JSON 返回优化结果：\n"
                + objectMapper.writeValueAsString(input);
    }

    /** 解析 chat/completions 响应；结构不符或关键字段缺失返回 null（触发降级） */
    Result parseResult(String responseBody, Request request) {
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode contentNode = root.path("choices").path(0).path("message").path("content");
            if (!contentNode.isTextual()) {
                return null;
            }
            String text = stripCodeFence(contentNode.asText());
            JsonNode out = objectMapper.readTree(text);
            String title = textField(out, "title");
            String summary = textField(out, "summary");
            String content = textField(out, "content");
            if (title == null || summary == null || content == null) {
                return null;
            }
            // 原文有内容、优化稿却为空视为异常，降级本地引擎
            if ((hasText(request.title()) && title.isBlank())
                    || (hasText(request.summary()) && summary.isBlank())
                    || (hasText(request.content()) && content.isBlank())) {
                return null;
            }
            // 原文为空的字段强制空串，防止模型自行补写
            if (!hasText(request.title())) title = "";
            if (!hasText(request.summary())) summary = "";
            if (!hasText(request.content())) content = "";
            return new Result(title, summary, content,
                    stringList(out.path("changes")), stringList(out.path("suggestions")), "deepseek");
        } catch (Exception e) {
            return null;
        }
    }

    private static String stripCodeFence(String text) {
        String t = text == null ? "" : text.trim();
        if (t.startsWith("```")) {
            int firstNewline = t.indexOf('\n');
            int lastFence = t.lastIndexOf("```");
            if (firstNewline >= 0 && lastFence > firstNewline) {
                return t.substring(firstNewline + 1, lastFence).trim();
            }
        }
        return t;
    }

    private static String textField(JsonNode node, String field) {
        JsonNode v = node.path(field);
        return v.isTextual() ? v.asText() : null;
    }

    private static List<String> stringList(JsonNode node) {
        List<String> list = new ArrayList<>();
        if (node.isArray()) {
            for (JsonNode item : node) {
                if (item.isTextual() && !item.asText().isBlank() && list.size() < 6) {
                    list.add(item.asText().trim());
                }
            }
        }
        return list;
    }

    private static int len(String s) {
        return s == null ? 0 : s.length();
    }

    private static boolean hasText(String s) {
        return s != null && !s.isBlank();
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }
}
