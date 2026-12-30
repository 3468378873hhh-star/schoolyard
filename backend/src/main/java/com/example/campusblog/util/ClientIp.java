package com.example.campusblog.util;

import jakarta.servlet.http.HttpServletRequest;

/**
 * 真实客户端 IP 解析（v3.1.0 安全修复）。
 *
 * <p>此前取 X-Forwarded-For 首段：该头可由客户端任意伪造（Render/Cloudflare
 * 只在尾部追加、不剥离入站值），攻击者轮换伪造值即可绕过限流与登录锁定。
 *
 * <p>新策略（按可信度排序）：
 * <ol>
 *   <li>True-Client-Ip / Cf-Connecting-Ip：Render 前置 Cloudflare 边缘写入并
 *       覆盖客户端同名头，客户端无法伪造，优先采用（须为合法 IP 格式）；</li>
 *   <li>X-Forwarded-For 倒数第二段：链形如 [伪造..., 真实客户端, Cloudflare边缘]，
 *       倒数第二段是边缘追加的真实客户端，伪造段在其左侧不被采信；</li>
 *   <li>remoteAddr 兜底（本地直连开发）。</li>
 * </ol>
 */
public final class ClientIp {

    private ClientIp() {
    }

    public static String of(HttpServletRequest request) {
        if (request == null) {
            return "unknown";
        }
        String trueClient = validIp(request.getHeader("True-Client-Ip"));
        if (trueClient != null) {
            return trueClient;
        }
        String cf = validIp(request.getHeader("Cf-Connecting-Ip"));
        if (cf != null) {
            return cf;
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            String[] parts = forwarded.split(",");
            // 倒数第二段 = Cloudflare 边缘追加的真实客户端；只有一段时不可信，落到 remoteAddr
            if (parts.length >= 2) {
                String candidate = validIp(parts[parts.length - 2].trim());
                if (candidate != null) {
                    return candidate;
                }
            }
        }
        String remote = request.getRemoteAddr();
        return remote == null ? "unknown" : remote;
    }

    /** 仅接受 IPv4/IPv6 字面量，拒绝任意字符串污染限流 key */
    static String validIp(String value) {
        if (value == null) {
            return null;
        }
        String v = value.trim();
        if (v.isEmpty() || v.length() > 45) {
            return null;
        }
        if (v.matches("(\\d{1,3}\\.){3}\\d{1,3}")) {
            for (String octet : v.split("\\.")) {
                if (Integer.parseInt(octet) > 255) {
                    return null;
                }
            }
            return v;
        }
        if (v.contains(":") && v.matches("[0-9a-fA-F:]+")) {
            return v;
        }
        return null;
    }
}
