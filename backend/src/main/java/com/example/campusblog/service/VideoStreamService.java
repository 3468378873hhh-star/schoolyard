package com.example.campusblog.service;

import com.example.campusblog.entity.Video;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 视频流代理（v2.2.2）：种子/用户发布的 mp4/webm 直链源站（如 Google 存储域名）
 * 在国内常无法直连，浏览器直接加载会一直转圈。本服务由后端（新加坡）拉取源站
 * 并同域转发，前端播放器改用 {@code /api/video/stream/{id}} 即可播放。
 *
 * <p>要点：
 * <ul>
 *   <li>只代理数据库中已存视频的 URL（按 id 查），不接受任意 url 参数；</li>
 *   <li>防 SSRF（v2.6.0 加强）：域名白名单（默认种子视频源域名，可用环境变量
 *       VIDEO_PROXY_ALLOWED_HOSTS 追加，{@code *.example.com} 表示含子域名）；
 *       仅 http/https 的 80/443 端口、拒绝 URL 内嵌账号；目标主机解析出的每个 IP
 *       都必须是公网地址（拒绝环回/私网/链路本地/组播/保留段/IPv4 映射地址）；
 *       重定向手动跟随（最多 5 跳），每一跳都重新做白名单+公网校验；</li>
 *   <li>转发 Range / If-Range，透传 206 与 Content-Range/Content-Length/
 *       Content-Type/Accept-Ranges/ETag/Last-Modified，支持拖动进度；
 *       单次 Range 限幅 {@value #MAX_RANGE_BYTES} 字节，多段/非法 Range 忽略，
 *       防用代理当大文件下载通道长期占用连接；</li>
 *   <li>并发限制：全局同时代理 {@value #MAX_CONCURRENT} 路、单 IP {@value #MAX_CONCURRENT_PER_IP} 路，
 *       超限返回 503，避免拖垮 512MB 免费档实例；连接超时 10s、单跳读取超时 180s；</li>
 *   <li>流式拷贝（64KB 缓冲），不把整个视频读进内存（适配 512MB 免费档）；
 *       客户端断开（拖动/关页面）时静默结束；</li>
 *   <li>源站不可达/非 2xx（416 除外）返回 502 JSON，明确区分于视频不存在的 404。</li>
 * </ul>
 *
 * <p>白名单说明：用户自发布的外站 mp4 直链若域名不在白名单内，代理会返回 403
 * 并提示打开原链接；管理员可通过环境变量把可信域名加入白名单后重启生效。
 * archive.org 的下载会 302 到 *.archive.org 子域名，故白名单含通配子域。
 */
@Service
public class VideoStreamService {

    private static final Logger log = LoggerFactory.getLogger(VideoStreamService.class);

    private static final int MAX_REDIRECTS = 5;
    private static final Set<Integer> REDIRECT_STATUSES = Set.of(301, 302, 303, 307, 308);
    /** 单次 Range 最大字节数（32MB）：播放器分片请求远小于此，拖动不受影响 */
    static final long MAX_RANGE_BYTES = 32L * 1024 * 1024;
    static final int MAX_CONCURRENT = 8;
    static final int MAX_CONCURRENT_PER_IP = 4;
    private static final Pattern RANGE_PATTERN =
            Pattern.compile("(?i)^bytes=(\\d*)-(\\d*)$");

    /** 默认白名单：种子视频源域名（与 data.sql 中 mp4 直链域名一致） */
    private static final List<String> DEFAULT_ALLOWED_HOSTS = List.of(
            "archive.org", "*.archive.org",
            "commondatastorage.googleapis.com", "storage.googleapis.com",
            "media.w3.org",
            "interactive-examples.mdn.mozilla.net",
            "test-videos.co.uk", "*.test-videos.co.uk");

    private final List<String> allowedHosts;
    private final Semaphore globalPermits = new Semaphore(MAX_CONCURRENT);
    private final ConcurrentHashMap<String, AtomicInteger> perIpActive = new ConcurrentHashMap<>();

    public VideoStreamService(
            @Value("${app.video-proxy.allowed-hosts:}") String extraAllowedHosts) {
        List<String> hosts = new java.util.ArrayList<>(DEFAULT_ALLOWED_HOSTS);
        if (extraAllowedHosts != null && !extraAllowedHosts.isBlank()) {
            for (String host : extraAllowedHosts.split(",")) {
                String trimmed = host.trim().toLowerCase(Locale.ROOT);
                if (!trimmed.isEmpty() && !hosts.contains(trimmed)) {
                    hosts.add(trimmed);
                }
            }
        }
        this.allowedHosts = List.copyOf(hosts);
    }

    /** 全局复用：连接池 + HTTP/2；不自动跟随重定向（需逐跳做 SSRF 校验）。 */
    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    /** 是否为可代理的直链视频（parseUrl 把 mp4/webm 统一记为 sourceType=mp4，兼容 webm 字面量）。 */
    public boolean isProxyable(Video video) {
        if (video == null || video.getUrl() == null || video.getUrl().isBlank()) {
            return false;
        }
        String type = video.getSourceType() == null ? "" : video.getSourceType().toLowerCase(Locale.ROOT);
        return type.equals("mp4") || type.equals("webm");
    }

    /**
     * 把视频源站内容流式转发到响应。
     *
     * @param range   客户端 Range 头（可空）
     * @param ifRange 客户端 If-Range 头（可空）
     * @param head    是否 HEAD 请求（只回头不回体）
     */
    public void proxy(Video video, String range, String ifRange, boolean head,
                      String clientIp, HttpServletResponse response) throws IOException {
        // 并发限制（v2.6.0）：全局 + 单 IP，超限快速失败不排队
        String ip = clientIp == null || clientIp.isBlank() ? "unknown" : clientIp;
        AtomicInteger ipCount = perIpActive.computeIfAbsent(ip, k -> new AtomicInteger());
        if (ipCount.incrementAndGet() > MAX_CONCURRENT_PER_IP) {
            ipCount.decrementAndGet();
            sendError(response, 503, "同时播放的视频过多，请稍后再试");
            return;
        }
        if (!globalPermits.tryAcquire()) {
            ipCount.decrementAndGet();
            sendError(response, 503, "视频代理繁忙，请稍后再试");
            return;
        }
        try {
            doProxy(video, clampRange(range), ifRange, head, response);
        } finally {
            globalPermits.release();
            if (ipCount.decrementAndGet() <= 0) {
                perIpActive.remove(ip, ipCount);
            }
        }
    }

    private void doProxy(Video video, String range, String ifRange, boolean head,
                         HttpServletResponse response) throws IOException {
        URI uri;
        try {
            uri = URI.create(video.getUrl().trim());
        } catch (IllegalArgumentException e) {
            sendError(response, 502, "视频源地址不合法");
            return;
        }

        HttpResponse<InputStream> upstream;
        try {
            upstream = fetchWithRedirects(uri, range, ifRange, head);
        } catch (BlockedTargetException e) {
            log.warn("视频代理拒绝目标 videoId={} host={} reason={}", video.getId(), uri.getHost(), e.getMessage());
            sendError(response, 403, "该视频源不允许代理播放，请打开原链接观看");
            return;
        } catch (IOException e) {
            log.warn("视频代理拉取源站失败 videoId={} host={} err={}", video.getId(), uri.getHost(), e.toString());
            sendError(response, 502, "视频源站暂时无法访问，请稍后重试或打开原链接");
            return;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            sendError(response, 502, "视频加载被中断，请重试");
            return;
        }

        int status = upstream.statusCode();
        try (InputStream body = upstream.body()) {
            if (status != 200 && status != 206 && status != 416) {
                log.warn("视频代理源站返回异常 videoId={} host={} status={}", video.getId(), uri.getHost(), status);
                sendError(response, 502, "视频源站返回异常（" + status + "），请稍后重试或打开原链接");
                return;
            }
            response.setStatus(status);
            response.setHeader("Accept-Ranges",
                    upstream.headers().firstValue("accept-ranges").orElse("bytes"));
            upstream.headers().firstValue("content-range")
                    .ifPresent(v -> response.setHeader("Content-Range", v));
            upstream.headers().firstValue("etag")
                    .ifPresent(v -> response.setHeader("ETag", v));
            upstream.headers().firstValue("last-modified")
                    .ifPresent(v -> response.setHeader("Last-Modified", v));
            response.setContentType(upstream.headers().firstValue("content-type")
                    .filter(ct -> ct.toLowerCase(Locale.ROOT).startsWith("video/")
                            || ct.toLowerCase(Locale.ROOT).startsWith("application/octet-stream"))
                    .orElseGet(() -> guessContentType(video.getUrl())));
            upstream.headers().firstValueAsLong("content-length")
                    .ifPresent(response::setContentLengthLong);
            // 视频内容基本不变，允许浏览器/CDN 短缓存分片；private 避免共享缓存串话
            response.setHeader("Cache-Control", "private, max-age=3600");

            if (head || status == 416) {
                return;
            }
            OutputStream out = response.getOutputStream();
            byte[] buffer = new byte[64 * 1024];
            int n;
            try {
                while ((n = body.read(buffer)) != -1) {
                    out.write(buffer, 0, n);
                }
                out.flush();
            } catch (IOException e) {
                // 客户端拖动进度/关闭页面会主动断开，属正常现象，不当错误处理
                log.debug("视频代理转发中断（客户端断开）videoId={} err={}", video.getId(), e.toString());
            }
        }
    }

    /** 手动跟随重定向：每一跳都重新做公网校验，Range 头全程携带。 */
    private HttpResponse<InputStream> fetchWithRedirects(URI uri, String range, String ifRange,
                                                         boolean head)
            throws IOException, InterruptedException {
        URI current = uri;
        for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
            assertPublicHttpTarget(current);
            HttpRequest.Builder builder = HttpRequest.newBuilder(current)
                    .timeout(Duration.ofSeconds(180)) // 单跳读取超时（Range 已限幅，正常分片远小于此）
                    .header("User-Agent", "CampusBlog-VideoProxy/2.2.2")
                    .header("Accept", "video/*,*/*;q=0.8")
                    // 明确不要压缩：gzip 会破坏 Content-Length 与 Range 语义
                    .header("Accept-Encoding", "identity");
            if (range != null && !range.isBlank()) {
                builder.header("Range", range);
            }
            if (ifRange != null && !ifRange.isBlank()) {
                builder.header("If-Range", ifRange);
            }
            if (head) {
                builder.method("HEAD", HttpRequest.BodyPublishers.noBody());
            } else {
                builder.GET();
            }
            HttpResponse<InputStream> resp =
                    HTTP_CLIENT.send(builder.build(), HttpResponse.BodyHandlers.ofInputStream());
            if (!REDIRECT_STATUSES.contains(resp.statusCode())) {
                return resp;
            }
            String location = resp.headers().firstValue("location").orElse(null);
            resp.body().close();
            if (location == null || hop == MAX_REDIRECTS) {
                throw new IOException("源站重定向异常（status=" + resp.statusCode() + "）");
            }
            current = current.resolve(location);
        }
        throw new IOException("源站重定向次数过多");
    }

    /**
     * SSRF 防护：域名白名单 + 仅 http/https 标准端口 + 拒绝内嵌账号；
     * 主机名解析出的全部地址都必须是公网单播地址。
     * 注：解析与实际连接之间存在理论上的 DNS rebinding 窗口，白名单域名
     * 均为知名公开存储服务，本场景风险可接受；校验已挡住直填内网 IP/域名的情况。
     */
    private void assertPublicHttpTarget(URI uri) throws IOException {
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!scheme.equals("http") && !scheme.equals("https")) {
            throw new BlockedTargetException("仅允许 http/https 视频源");
        }
        if (uri.getUserInfo() != null) {
            throw new BlockedTargetException("视频源地址不允许内嵌账号");
        }
        int port = uri.getPort();
        if (port != -1 && port != 80 && port != 443) {
            throw new BlockedTargetException("视频源端口不允许");
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new BlockedTargetException("视频源缺少主机名");
        }
        if (!isAllowedHost(host)) {
            throw new BlockedTargetException("视频源域名不在代理白名单内: " + host);
        }
        InetAddress[] addresses;
        try {
            addresses = InetAddress.getAllByName(host);
        } catch (UnknownHostException e) {
            throw new IOException("视频源域名无法解析: " + host, e);
        }
        for (InetAddress addr : addresses) {
            if (isNonPublicAddress(addr)) {
                throw new BlockedTargetException("视频源指向非公网地址");
            }
        }
    }

    /** 白名单匹配：精确域名，或 *.suffix 通配子域名（不含裸 suffix 本身，除非另行列出） */
    boolean isAllowedHost(String host) {
        String h = host.toLowerCase(Locale.ROOT);
        for (String allowed : allowedHosts) {
            if (allowed.startsWith("*.")) {
                if (h.endsWith(allowed.substring(1)) && h.length() > allowed.length() - 1) {
                    return true;
                }
            } else if (h.equals(allowed)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Range 限幅（v2.6.0）：只接受单段 bytes=a-b / bytes=a- / bytes=-n，
     * 跨度超过上限时截断末端（播放器会按 Content-Range 继续请求后续分片，
     * 206 拖动不受影响）；多段/非法 Range 返回 null 表示不转发（源站回 200）。
     */
    static String clampRange(String range) {
        if (range == null || range.isBlank()) {
            return null;
        }
        Matcher m = RANGE_PATTERN.matcher(range.trim());
        if (!m.matches() || (m.group(1).isEmpty() && m.group(2).isEmpty())) {
            return null;
        }
        try {
            if (m.group(1).isEmpty()) {
                long suffix = Long.parseLong(m.group(2));
                if (suffix <= 0) {
                    return null;
                }
                return "bytes=-" + Math.min(suffix, MAX_RANGE_BYTES);
            }
            long start = Long.parseLong(m.group(1));
            long end = m.group(2).isEmpty()
                    ? start + MAX_RANGE_BYTES - 1
                    : Math.min(Long.parseLong(m.group(2)), start + MAX_RANGE_BYTES - 1);
            if (end < start) {
                return null;
            }
            return "bytes=" + start + "-" + end;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 非公网地址判定（含 IPv4 映射 IPv6、文档/丢弃等保留段） */
    static boolean isNonPublicAddress(InetAddress addr) {
        if (addr.isLoopbackAddress() || addr.isSiteLocalAddress() || addr.isLinkLocalAddress()
                || addr.isMulticastAddress() || addr.isAnyLocalAddress()) {
            return true;
        }
        byte[] b = addr.getAddress();
        if (b.length == 16) {
            // IPv4 映射地址 ::ffff:a.b.c.d：按内嵌 IPv4 再判一次
            boolean mapped = true;
            for (int i = 0; i < 10; i++) {
                mapped &= b[i] == 0;
            }
            mapped &= (b[10] & 0xFF) == 0xFF && (b[11] & 0xFF) == 0xFF;
            if (mapped) {
                try {
                    return isNonPublicAddress(InetAddress.getByAddress(
                            new byte[]{b[12], b[13], b[14], b[15]}));
                } catch (UnknownHostException e) {
                    return true;
                }
            }
            int a0 = b[0] & 0xFF;
            int a1 = b[1] & 0xFF;
            // 2001:db8::/32 文档段、100::/64 丢弃段
            if (a0 == 0x20 && a1 == 0x01 && (b[2] & 0xFF) == 0x0D && (b[3] & 0xFF) == 0xB8) {
                return true;
            }
            return a0 == 0x01 && a1 == 0x00 && b[2] == 0 && b[3] == 0
                    && b[4] == 0 && b[5] == 0 && b[6] == 0 && b[7] == 0;
        }
        return isReservedAddress(addr);
    }

    /** 补充 Java 未覆盖的保留段：100.64.0.0/10（CGNAT）、192.0.0.0/24、198.18.0.0/15、240.0.0.0/4。 */
    private static boolean isReservedAddress(InetAddress addr) {
        byte[] b = addr.getAddress();
        if (b.length != 4) {
            return false; // IPv6 已由 isSiteLocal（fc00::/7）/isLinkLocal（fe80::/10）等覆盖
        }
        int a0 = b[0] & 0xFF;
        int a1 = b[1] & 0xFF;
        int a2 = b[2] & 0xFF;
        if (a0 == 100 && a1 >= 64 && a1 <= 127) return true;
        if (a0 == 192 && a1 == 0 && a2 == 0) return true;
        if (a0 == 198 && (a1 == 18 || a1 == 19)) return true;
        return a0 >= 240;
    }

    private String guessContentType(String url) {
        String u = url.toLowerCase(Locale.ROOT);
        if (u.contains(".webm")) return "video/webm";
        return "video/mp4";
    }

    private void sendError(HttpServletResponse response, int status, String message) throws IOException {
        if (response.isCommitted()) {
            return;
        }
        response.reset();
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"success\":false,\"message\":\"" + message + "\"}");
    }

    /** 目标被 SSRF 策略拒绝（与源站故障区分，返回 403 而非 502）。 */
    private static class BlockedTargetException extends IOException {
        BlockedTargetException(String message) {
            super(message);
        }
        private static final long serialVersionUID = 1L;
    }
}
