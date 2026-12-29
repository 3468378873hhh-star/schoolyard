package com.example.campusblog.service;

import com.example.campusblog.entity.User;
import com.example.campusblog.mapper.UserMapper;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

/**
 * 登录态（v2.6.0 安全审计新增）：此前系统没有任何服务端登录态，
 * 前端把 userId 放在请求体/参数里，后端照单全收——任何人改个 id 就能
 * 冒充他人发帖、删他人文章、重置他人密码。本服务补上真正的登录态：
 *
 * <ul>
 *   <li>登录/注册成功时下发签名令牌：{@code v1.<userId>.<过期时间>.<密码指纹>.<HMAC>}，
 *       以 HttpOnly Cookie（{@code campus_auth}，SameSite=Lax）下发。
 *       前端 v2.5.0 经同源 nginx 代理访问 /api，浏览器会自动携带 Cookie，
 *       因此<b>无需改前端</b>即可生效；同时接受 {@code Authorization: Bearer} 头，
 *       供未来前端/API 客户端使用。</li>
 *   <li>令牌含密码指纹（密码哈希的 SHA-256 前 16 位十六进制）：改密码后旧令牌自动失效。</li>
 *   <li>每次校验都回查数据库确认用户存在且未禁用，角色以数据库为准，
 *       请求体里伪造的 role/authorId/userId 一律不采信。</li>
 *   <li>签名密钥取环境变量 APP_AUTH_SECRET，未配置时回退 DB_PASSWORD
 *       （部署环境已有、且不公开，重启后令牌不失效）；两者皆无则随机生成，
 *       此时重启会使已登录用户需重新登录（日志会告警）。</li>
 * </ul>
 *
 * <p>注意：部署本版后，之前已登录（只有 localStorage、无 Cookie）的用户
 * 做写操作会被提示重新登录，重新登录一次即可。
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    public static final String COOKIE_NAME = "campus_auth";
    /** 令牌有效期 7 天 */
    private static final long TOKEN_TTL_SECONDS = 7 * 24 * 3600L;

    private final UserMapper userMapper;
    private final byte[] secret;

    public AuthService(UserMapper userMapper,
                       @Value("${app.auth.secret:}") String configuredSecret) {
        this.userMapper = userMapper;
        if (configuredSecret != null && !configuredSecret.isBlank()) {
            // 密钥本身不直接用，先哈希成固定长度，避免弱口令直接当 HMAC 密钥
            this.secret = sha256("campus-blog-auth:" + configuredSecret);
        } else {
            byte[] random = new byte[32];
            new SecureRandom().nextBytes(random);
            this.secret = random;
            log.warn("未配置 APP_AUTH_SECRET（且无 DB_PASSWORD 回退），登录令牌密钥随机生成，"
                    + "服务重启后已登录用户需重新登录；生产环境请设置 APP_AUTH_SECRET 环境变量");
        }
    }

    /** 为用户签发令牌（user 须含密码哈希，用于计算密码指纹） */
    public String issueToken(User user) {
        long exp = Instant.now().getEpochSecond() + TOKEN_TTL_SECONDS;
        String payload = "v1." + user.getId() + "." + exp + "." + passwordFingerprint(user.getPassword());
        return payload + "." + sign(payload);
    }

    /** 登录/注册成功后把令牌写入 HttpOnly Cookie（按 id 回查密码哈希算指纹，入参用户对象密码可能已清空） */
    public void writeAuthCookie(HttpServletRequest request, HttpServletResponse response, Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            return;
        }
        String token = issueToken(user);
        boolean secure = request.isSecure()
                || "https".equalsIgnoreCase(request.getHeader("X-Forwarded-Proto"));
        StringBuilder cookie = new StringBuilder()
                .append(COOKIE_NAME).append('=').append(token)
                .append("; Path=/; HttpOnly; SameSite=Lax; Max-Age=").append(TOKEN_TTL_SECONDS);
        if (secure) {
            cookie.append("; Secure");
        }
        response.addHeader("Set-Cookie", cookie.toString());
    }

    /** 清除登录 Cookie（退出登录时调用；属性与写入时一致，确保浏览器真正删除） */
    public void clearAuthCookie(HttpServletRequest request, HttpServletResponse response) {
        boolean secure = request != null && (request.isSecure()
                || "https".equalsIgnoreCase(request.getHeader("X-Forwarded-Proto")));
        response.addHeader("Set-Cookie",
                COOKIE_NAME + "=; Path=/; HttpOnly; SameSite=Lax; Max-Age=0"
                        + (secure ? "; Secure" : ""));
    }

    /**
     * 解析当前登录用户：校验令牌签名/过期/密码指纹，并回查数据库确认账号启用。
     *
     * @return 登录用户（含角色，密码字段已清空）；未登录或令牌无效返回 null
     */
    public User currentUser(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String token = extractToken(request);
        if (token == null) {
            return null;
        }
        String[] parts = token.split("\\.");
        if (parts.length != 5 || !"v1".equals(parts[0])) {
            return null;
        }
        String payload = parts[0] + "." + parts[1] + "." + parts[2] + "." + parts[3];
        if (!MessageDigest.isEqual(sign(payload).getBytes(StandardCharsets.UTF_8),
                parts[4].getBytes(StandardCharsets.UTF_8))) {
            return null;
        }
        long userId;
        long exp;
        try {
            userId = Long.parseLong(parts[1]);
            exp = Long.parseLong(parts[2]);
        } catch (NumberFormatException e) {
            return null;
        }
        if (exp < Instant.now().getEpochSecond()) {
            return null;
        }
        User user = userMapper.selectById(userId);
        if (user == null || (user.getStatus() != null && user.getStatus() != 1)) {
            return null;
        }
        if (!MessageDigest.isEqual(passwordFingerprint(user.getPassword())
                        .getBytes(StandardCharsets.UTF_8),
                parts[3].getBytes(StandardCharsets.UTF_8))) {
            return null;
        }
        user.setPassword(null);
        return user;
    }

    /** 当前登录用户 id，未登录返回 null（只读个性化接口用） */
    public Long currentUserId(HttpServletRequest request) {
        User user = currentUser(request);
        return user == null ? null : user.getId();
    }

    public boolean isAdmin(User user) {
        return user != null && user.getRole() != null && user.getRole() == 1;
    }

    /** 是否为资源作者本人或管理员 */
    public boolean isOwnerOrAdmin(User user, Long ownerId) {
        return user != null && (isAdmin(user)
                || (ownerId != null && ownerId.equals(user.getId())));
    }

    private String extractToken(HttpServletRequest request) {
        String authorization = request.getHeader("Authorization");
        if (authorization != null && authorization.startsWith("Bearer ")) {
            String token = authorization.substring("Bearer ".length()).trim();
            if (!token.isEmpty()) {
                return token;
            }
        }
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if (COOKIE_NAME.equals(cookie.getName())
                        && cookie.getValue() != null && !cookie.getValue().isBlank()) {
                    return cookie.getValue().trim();
                }
            }
        }
        return null;
    }

    private String sign(String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            byte[] raw = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        } catch (Exception e) {
            throw new IllegalStateException("令牌签名失败", e);
        }
    }

    /** 密码指纹：不暴露密码哈希本身，改密码后指纹变化使旧令牌失效 */
    private String passwordFingerprint(String passwordHash) {
        if (passwordHash == null) {
            return "none";
        }
        return HexFormat.of().formatHex(sha256(passwordHash)).substring(0, 16);
    }

    private static byte[] sha256(String text) {
        try {
            return MessageDigest.getInstance("SHA-256")
                    .digest(text.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 不可用", e);
        }
    }
}
