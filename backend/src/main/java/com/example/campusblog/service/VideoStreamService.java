package com.example.campusblog.service;

import com.example.campusblog.entity.Video;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
import java.util.Locale;
import java.util.Set;

/**
 * 视频流代理（v2.2.2）：种子/用户发布的 mp4/webm 直链源站（如 Google 存储域名）
 * 在国内常无法直连，浏览器直接加载会一直转圈。本服务由后端（新加坡）拉取源站
 * 并同域转发，前端播放器改用 {@code /api/video/stream/{id}} 即可播放。
 *
 * <p>要点：
 * <ul>
 *   <li>只代理数据库中已存视频的 URL（按 id 查），不接受任意 url 参数；</li>
 *   <li>防 SSRF：仅 http/https，且目标主机解析出的每个 IP 都必须是公网地址
 *       （拒绝环回/私网/链路本地/组播/保留段）；重定向手动跟随（最多 5 跳），
 *       每一跳都重新校验，避免 302 跳进内网；</li>
 *   <li>转发 Range / If-Range，透传 206 与 Content-Range/Content-Length/
 *       Content-Type/Accept-Ranges/ETag/Last-Modified，支持拖动进度；</li>
 *   <li>流式拷贝（64KB 缓冲），不把整个视频读进内存（适配 512MB 免费档）；
 *       客户端断开（拖动/关页面）时静默结束；</li>
 *   <li>源站不可达/非 2xx（416 除外）返回 502 JSON，明确区分于视频不存在的 404。</li>
 * </ul>
 */
@Service
public class VideoStreamService {

    private static final Logger log = LoggerFactory.getLogger(VideoStreamService.class);

    private static final int MAX_REDIRECTS = 5;
    private static final Set<Integer> REDIRECT_STATUSES = Set.of(301, 302, 303, 307, 308);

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
                    .timeout(Duration.ofMinutes(30))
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
     * SSRF 防护：仅 http/https；主机名解析出的全部地址都必须是公网单播地址。
     * 注：解析与实际连接之间存在理论上的 DNS rebinding 窗口，本场景（仅代理已入库
     * 视频、后端无内网敏感服务）风险可接受；校验已挡住直填内网 IP/域名的情况。
     */
    private void assertPublicHttpTarget(URI uri) throws IOException {
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!scheme.equals("http") && !scheme.equals("https")) {
            throw new BlockedTargetException("仅允许 http/https 视频源");
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new BlockedTargetException("视频源缺少主机名");
        }
        InetAddress[] addresses;
        try {
            addresses = InetAddress.getAllByName(host);
        } catch (UnknownHostException e) {
            throw new IOException("视频源域名无法解析: " + host, e);
        }
        for (InetAddress addr : addresses) {
            if (addr.isLoopbackAddress() || addr.isSiteLocalAddress() || addr.isLinkLocalAddress()
                    || addr.isMulticastAddress() || addr.isAnyLocalAddress()
                    || isReservedAddress(addr)) {
                throw new BlockedTargetException("视频源指向非公网地址");
            }
        }
    }

    /** 补充 Java 未覆盖的保留段：100.64.0.0/10（CGNAT）、192.0.0.0/24、198.18.0.0/15、240.0.0.0/4。 */
    private boolean isReservedAddress(InetAddress addr) {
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
