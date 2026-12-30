package com.example.campusblog.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 接口限流（v2.2.0）：令牌桶，按「IP + 路径分组」计数。
 *
 * <p>分组（同一 IP 在组内共享额度，防轮换路径绕过）：
 * <ul>
 *   <li>login：POST /api/user/login、/api/user/reset-password/** —— 默认 10 次/分钟/IP（防爆破）；</li>
 *   <li>write：其余 POST/PUT/DELETE/PATCH —— 默认 30 次/分钟/IP；</li>
 *   <li>read：GET/HEAD 等读接口 —— 默认 300 次/分钟/IP；</li>
 *   <li>stream：GET/HEAD /api/video/stream/** 视频流代理 —— 默认 600 次/分钟/IP
 *       （播放器拖动进度会发多次 Range 请求，单独分组避免挤占普通读额度）。</li>
 * </ul>
 * 桶容量 = 每分钟额度（允许等量突发），匀速补充（额度/60 每秒）。
 * 超限返回 HTTP 429 + JSON {@code {success:false,message:"请求过于频繁，请稍后再试"}}
 * 并带 Retry-After 头（秒）。
 *
 * <p>豁免：OPTIONS 预检、非 /api/ 路径（静态资源/上传文件）、健康检查 GET /api/category
 * （Render 探活 + 它本身有本地缓存，不打 DB）。
 *
 * <p>IP 取 X-Forwarded-For 第一个（Render 在代理后，remoteAddr 是代理 IP）；
 * 无该头时用 remoteAddr。注意：若后端被直连绕过代理，该头可伪造——
 * 当前部署只经 Render 代理暴露，风险可接受；将来直连暴露时应改走可信代理校验。
 *
 * <p>内存防泄漏：桶对象仅两个数值字段；每 {@value #CLEANUP_EVERY} 次请求机会式清理
 * 闲置超 {@value #IDLE_EVICT_MILLIS}ms 且已回满的桶；桶总数硬上限
 * {@value #MAX_BUCKETS}，清理后仍超限时新 IP 暂时不建桶（fail-open 放行，
 * 避免攻击者用海量伪造 IP 撑爆 512MB 内存；已有桶照常限流）。
 *
 * <p>开关与额度可经环境变量调整（见 application.yml app.rate-limit.*），默认开启。
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class RateLimitFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RateLimitFilter.class);

    private static final int MAX_BUCKETS = 20_000;
    private static final long CLEANUP_EVERY = 1_000;
    private static final long IDLE_EVICT_MILLIS = 10 * 60 * 1000L;

    private final boolean enabled;
    private final int loginPerMinute;
    private final int writePerMinute;
    private final int readPerMinute;
    private final int streamPerMinute;
    private final int videoUploadPerMinute;

    private final ConcurrentHashMap<String, Bucket> buckets = new ConcurrentHashMap<>();
    private final AtomicLong requestCounter = new AtomicLong();

    public RateLimitFilter(
            @Value("${app.rate-limit.enabled:true}") boolean enabled,
            @Value("${app.rate-limit.login-per-minute:10}") int loginPerMinute,
            @Value("${app.rate-limit.write-per-minute:30}") int writePerMinute,
            @Value("${app.rate-limit.read-per-minute:300}") int readPerMinute,
            @Value("${app.rate-limit.stream-per-minute:600}") int streamPerMinute,
            @Value("${app.rate-limit.video-upload-per-minute:6}") int videoUploadPerMinute) {
        this.enabled = enabled;
        this.loginPerMinute = Math.max(1, loginPerMinute);
        this.writePerMinute = Math.max(1, writePerMinute);
        this.readPerMinute = Math.max(1, readPerMinute);
        this.streamPerMinute = Math.max(1, streamPerMinute);
        this.videoUploadPerMinute = Math.max(1, videoUploadPerMinute);
    }

    /** 令牌桶：tokens 当前令牌数，lastRefillMillis 上次补充/访问时间 */
    private static final class Bucket {
        private double tokens;
        private long lastRefillMillis;

        Bucket(double tokens, long now) {
            this.tokens = tokens;
            this.lastRefillMillis = now;
        }
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        if (!enabled || isExempt(request)) {
            chain.doFilter(request, response);
            return;
        }
        String group = groupOf(request);
        int limitPerMinute = switch (group) {
            case "login" -> loginPerMinute;
            case "write" -> writePerMinute;
            case "stream" -> streamPerMinute;
            case "video-upload" -> videoUploadPerMinute;
            default -> readPerMinute;
        };
        long retryAfterSeconds = tryAcquire(clientIp(request) + "|" + group, limitPerMinute);
        if (retryAfterSeconds > 0) {
            reject(response, retryAfterSeconds);
            return;
        }
        chain.doFilter(request, response);
    }

    private boolean isExempt(HttpServletRequest request) {
        String method = request.getMethod();
        if ("OPTIONS".equalsIgnoreCase(method)) {
            return true;
        }
        String path = request.getRequestURI();
        if (path == null || !path.startsWith("/api/")) {
            return true;
        }
        // 健康检查：Render 探活打 GET /api/health（v3.0.4 起不查 DB），
        // /api/category 为旧探活路径一并豁免防误伤（该接口另有本地缓存）
        return "GET".equalsIgnoreCase(method)
                && ("/api/health".equals(path) || "/api/category".equals(path));
    }

    private String groupOf(HttpServletRequest request) {
        String method = request.getMethod();
        String path = request.getRequestURI();
        if ("POST".equalsIgnoreCase(method) && "/api/file/upload/video".equals(path)) {
            return "video-upload";
        }
        if ("POST".equalsIgnoreCase(method)
                && ("/api/user/login".equals(path) || path.startsWith("/api/user/reset-password"))) {
            return "login";
        }
        if (("GET".equalsIgnoreCase(method) || "HEAD".equalsIgnoreCase(method))
                && path.startsWith("/api/video/stream/")) {
            return "stream";
        }
        if ("POST".equalsIgnoreCase(method) || "PUT".equalsIgnoreCase(method)
                || "DELETE".equalsIgnoreCase(method) || "PATCH".equalsIgnoreCase(method)) {
            return "write";
        }
        return "read";
    }

    /** 取真实 IP：X-Forwarded-For 第一个（Render 代理后），无则 remoteAddr */
    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            String first = forwarded.split(",", 2)[0].trim();
            if (!first.isEmpty() && first.length() <= 64) {
                return first;
            }
        }
        String remote = request.getRemoteAddr();
        return remote == null ? "unknown" : remote;
    }

    /**
     * 尝试取 1 个令牌。
     *
     * @return 0=放行；&gt;0=拒绝，建议等待秒数（Retry-After）
     */
    private long tryAcquire(String key, int limitPerMinute) {
        long now = System.currentTimeMillis();
        if (requestCounter.incrementAndGet() % CLEANUP_EVERY == 0) {
            cleanup(now);
        }
        Bucket bucket = buckets.get(key);
        if (bucket == null) {
            if (buckets.size() >= MAX_BUCKETS) {
                cleanup(now);
                if (buckets.size() >= MAX_BUCKETS) {
                    // 桶表已满且清不掉：新 IP fail-open，优先保内存不被撑爆
                    log.warn("RateLimit 桶表已达上限 {}，新 IP 暂时不限流", MAX_BUCKETS);
                    return 0;
                }
            }
            bucket = buckets.computeIfAbsent(key, k -> new Bucket(limitPerMinute, now));
        }
        double refillPerMillis = limitPerMinute / 60_000.0;
        synchronized (bucket) {
            double elapsed = Math.max(0, now - bucket.lastRefillMillis);
            bucket.tokens = Math.min(limitPerMinute, bucket.tokens + elapsed * refillPerMillis);
            bucket.lastRefillMillis = now;
            if (bucket.tokens >= 1.0) {
                bucket.tokens -= 1.0;
                return 0;
            }
            double deficit = 1.0 - bucket.tokens;
            return Math.max(1L, (long) Math.ceil(deficit / (refillPerMillis * 1000.0)));
        }
    }

    /** 清理闲置已久的桶（令牌早已回满，删掉等价于新建满桶，无语义变化） */
    private void cleanup(long now) {
        buckets.entrySet().removeIf(e -> {
            Bucket b = e.getValue();
            synchronized (b) {
                return now - b.lastRefillMillis > IDLE_EVICT_MILLIS;
            }
        });
    }

    private void reject(HttpServletResponse response, long retryAfterSeconds) throws IOException {
        response.setStatus(429);
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Retry-After", String.valueOf(retryAfterSeconds));
        // 本过滤器排在 CorsFilter 之前时，手动补 CORS 头，前端才能读到 429 的 JSON
        if (!response.containsHeader("Access-Control-Allow-Origin")) {
            response.setHeader("Access-Control-Allow-Origin", "*");
        }
        response.getWriter().write("{\"success\":false,\"message\":\"请求过于频繁，请稍后再试\"}");
    }
}
