package com.example.campusblog.service;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 登录失败限流/临时锁定（v2.6.0）：与 RateLimitFilter 的「登录 10 次/分钟/IP」
 * 令牌桶互补——令牌桶只限制速率，攻击者仍可长期低速爆破；本服务按失败次数锁定：
 *
 * <ul>
 *   <li>同一「账号 + IP」连续失败 {@value #PAIR_MAX_FAILURES} 次 → 锁定 {@value #LOCK_MINUTES} 分钟；</li>
 *   <li>同一 IP 对任意账号累计失败 {@value #IP_MAX_FAILURES} 次（窗口内）→ 锁定 {@value #LOCK_MINUTES} 分钟，
 *       防轮换账号撞库；</li>
 *   <li>不做纯账号维度锁定，避免攻击者故意输错密码把管理员锁在门外（拒绝服务）；</li>
 *   <li>登录成功清除该「账号 + IP」的失败计数，正常用户输错一两次不受影响。</li>
 * </ul>
 *
 * <p>状态存内存（单实例部署足够）；桶数有上限防伪造 IP/用户名撑爆内存。
 */
@Service
public class LoginAttemptService {

    private static final Logger log = LoggerFactory.getLogger(LoginAttemptService.class);

    static final int PAIR_MAX_FAILURES = 5;
    static final int IP_MAX_FAILURES = 20;
    static final long LOCK_MINUTES = 15;
    private static final long LOCK_MILLIS = LOCK_MINUTES * 60_000L;
    /** 失败计数窗口：超过该时长无新失败则计数清零 */
    private static final long WINDOW_MILLIS = LOCK_MILLIS;
    private static final int MAX_ENTRIES = 20_000;

    private static final class Attempts {
        private int failures;
        private long lastFailureMillis;
        private long lockedUntilMillis;
    }

    private final ConcurrentHashMap<String, Attempts> byPair = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Attempts> byIp = new ConcurrentHashMap<>();

    /**
     * 登录前检查是否处于锁定期。
     *
     * @return 剩余锁定秒数，0 表示未锁定可尝试登录
     */
    public long lockedRemainingSeconds(String username, HttpServletRequest request) {
        long now = System.currentTimeMillis();
        long remain = Math.max(remaining(byPair.get(pairKey(username, request)), now),
                remaining(byIp.get(ipKey(request)), now));
        return remain <= 0 ? 0 : (remain + 999) / 1000;
    }

    /** 记录一次登录失败（用户名不存在与密码错误同等计数，防账号枚举加速） */
    public void recordFailure(String username, HttpServletRequest request) {
        long now = System.currentTimeMillis();
        boolean pairLocked = bump(byPair, pairKey(username, request), PAIR_MAX_FAILURES, now);
        boolean ipLocked = bump(byIp, ipKey(request), IP_MAX_FAILURES, now);
        if (pairLocked || ipLocked) {
            log.warn("登录失败次数过多已临时锁定 username={} ip={} 锁定{}分钟",
                    username, clientIp(request), LOCK_MINUTES);
        }
    }

    /** 登录成功：清除该账号+IP 的失败计数 */
    public void recordSuccess(String username, HttpServletRequest request) {
        byPair.remove(pairKey(username, request));
    }

    private long remaining(Attempts attempts, long now) {
        if (attempts == null) {
            return 0;
        }
        synchronized (attempts) {
            return attempts.lockedUntilMillis - now;
        }
    }

    /** @return 本次失败是否触发了锁定 */
    private boolean bump(ConcurrentHashMap<String, Attempts> map, String key,
                         int maxFailures, long now) {
        if (map.size() >= MAX_ENTRIES) {
            // 清理过期条目；仍满则放弃记录新条目（fail-open 保内存，已有锁定照常生效）
            map.entrySet().removeIf(e -> {
                Attempts a = e.getValue();
                synchronized (a) {
                    return now - a.lastFailureMillis > WINDOW_MILLIS
                            && a.lockedUntilMillis <= now;
                }
            });
            if (map.size() >= MAX_ENTRIES && !map.containsKey(key)) {
                return false;
            }
        }
        Attempts attempts = map.computeIfAbsent(key, k -> new Attempts());
        synchronized (attempts) {
            if (attempts.lockedUntilMillis > now) {
                return false;
            }
            if (now - attempts.lastFailureMillis > WINDOW_MILLIS) {
                attempts.failures = 0;
            }
            attempts.failures++;
            attempts.lastFailureMillis = now;
            if (attempts.failures >= maxFailures) {
                attempts.lockedUntilMillis = now + LOCK_MILLIS;
                attempts.failures = 0;
                return true;
            }
            return false;
        }
    }

    private String pairKey(String username, HttpServletRequest request) {
        String name = username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
        if (name.length() > 64) {
            name = name.substring(0, 64);
        }
        return name + "|" + clientIp(request);
    }

    private String ipKey(HttpServletRequest request) {
        return clientIp(request);
    }

    /** 取真实 IP：与 RateLimitFilter 一致，X-Forwarded-For 第一个（Render 代理后） */
    public static String clientIp(HttpServletRequest request) {
        if (request == null) {
            return "unknown";
        }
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
}
