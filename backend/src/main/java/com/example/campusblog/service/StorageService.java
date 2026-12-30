package com.example.campusblog.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * 文件存储抽象（v2.7.0，借鉴 mogu_blog_v2 / x-file-storage 的「存储与业务分离」
 * 思路原创实现，零新依赖）：
 * <ul>
 *   <li>默认 local：写入 ./uploads/，返回 /uploads/xxx（前端同域 rewrite 到后端）。</li>
 *   <li>s3：S3 兼容对象存储（Cloudflare R2 / MinIO / AWS S3 等），用 JDK HttpClient
 *       + AWS Signature V4 签名 PUT 原创实现，不引入 SDK。由环境变量开启：
 *       APP_STORAGE_TYPE=s3、APP_S3_ENDPOINT、APP_S3_BUCKET、
 *       APP_S3_ACCESS_KEY、APP_S3_SECRET_KEY、APP_S3_PUBLIC_BASE_URL（可选，
 *       缺省用 endpoint/bucket 拼）、APP_S3_REGION（可选，R2 用 auto）。</li>
 * </ul>
 * 配置不全时明确抛错，绝不静默回退到本地盘冒充已存对象存储。
 * 注意：Render 免费档无持久盘，local 模式下上传文件在服务重启/重新部署后会丢失；
 * 线上长期保存必须由站长本人开通对象存储并填环境变量（见 README）。
 */
@Service
public class StorageService {

    private final String type;
    private final String endpoint;
    private final String bucket;
    private final String accessKey;
    private final String secretKey;
    private final String publicBaseUrl;
    private final String region;

    public StorageService(
            @Value("${app.storage.type:local}") String type,
            @Value("${app.storage.s3.endpoint:}") String endpoint,
            @Value("${app.storage.s3.bucket:}") String bucket,
            @Value("${app.storage.s3.access-key:}") String accessKey,
            @Value("${app.storage.s3.secret-key:}") String secretKey,
            @Value("${app.storage.s3.public-base-url:}") String publicBaseUrl,
            @Value("${app.storage.s3.region:auto}") String region) {
        this.type = type == null ? "local" : type.trim().toLowerCase(Locale.ROOT);
        this.endpoint = trimSlash(endpoint);
        this.bucket = bucket == null ? "" : bucket.trim();
        this.accessKey = accessKey == null ? "" : accessKey.trim();
        this.secretKey = secretKey == null ? "" : secretKey.trim();
        this.publicBaseUrl = trimSlash(publicBaseUrl);
        this.region = region == null || region.isBlank() ? "auto" : region.trim();
    }

    public boolean isS3() {
        return "s3".equals(type);
    }

    /** 存储类型标识（local/s3），随上传响应返回，前端可如实提示易失风险 */
    public String type() {
        return isS3() ? "s3" : "local";
    }

    /**
     * 保存文件并返回可访问 URL。
     *
     * @throws IllegalStateException s3 模式配置不全（信息指明缺哪项）
     * @throws IOException           落盘或对象存储请求失败
     */
    public String store(byte[] bytes, String filename, String contentType) throws IOException {
        if (isS3()) {
            return storeS3(bytes, filename, contentType);
        }
        Path uploadPath = Paths.get("./uploads/");
        Files.createDirectories(uploadPath);
        Files.write(uploadPath.resolve(filename), bytes);
        return "/uploads/" + filename;
    }

    /**
     * 流式保存大文件（v3.0.7 视频上传）：local 直接流式落盘不进堆；
     * s3 用 UNSIGNED-PAYLOAD 签名流式 PUT，不预读全量字节算哈希。
     */
    public String storeStream(InputStream in, long size, String filename, String contentType)
            throws IOException {
        if (!isS3()) {
            Path uploadPath = Paths.get("./uploads/");
            Files.createDirectories(uploadPath);
            Files.copy(in, uploadPath.resolve(filename),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            return "/uploads/" + filename;
        }
        StringBuilder missing = new StringBuilder();
        if (endpoint.isBlank()) missing.append(" APP_S3_ENDPOINT");
        if (bucket.isBlank()) missing.append(" APP_S3_BUCKET");
        if (accessKey.isBlank()) missing.append(" APP_S3_ACCESS_KEY");
        if (secretKey.isBlank()) missing.append(" APP_S3_SECRET_KEY");
        if (missing.length() > 0) {
            throw new IllegalStateException(
                    "对象存储已开启（APP_STORAGE_TYPE=s3）但配置不全，缺少环境变量:" + missing
                            + "。请补齐后重启服务，或将 APP_STORAGE_TYPE 改回 local。");
        }
        String key = "uploads/" + filename;
        URI uri = URI.create(endpoint + "/" + bucket + "/" + key);
        ZonedDateTime now = ZonedDateTime.now(ZoneOffset.UTC);
        String amzDate = now.format(DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'"));
        String dateStamp = now.format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        Map<String, String> headers = new TreeMap<>();
        headers.put("content-length", String.valueOf(size));
        headers.put("content-type", contentType);
        headers.put("host", uri.getHost() + (uri.getPort() > 0 ? ":" + uri.getPort() : ""));
        headers.put("x-amz-content-sha256", "UNSIGNED-PAYLOAD");
        headers.put("x-amz-date", amzDate);
        StringBuilder canonicalHeaders = new StringBuilder();
        headers.forEach((k, v) -> canonicalHeaders.append(k).append(':').append(v.trim()).append('\n'));
        String signedHeaders = String.join(";", headers.keySet());
        String canonicalRequest = "PUT\n" + uri.getRawPath() + "\n\n"
                + canonicalHeaders + "\n" + signedHeaders + "\nUNSIGNED-PAYLOAD";
        String scope = dateStamp + "/" + region + "/s3/aws4_request";
        String stringToSign = "AWS4-HMAC-SHA256\n" + amzDate + "\n" + scope + "\n"
                + sha256Hex(canonicalRequest.getBytes(StandardCharsets.UTF_8));
        byte[] signingKey = hmac(hmac(hmac(hmac(
                ("AWS4" + secretKey).getBytes(StandardCharsets.UTF_8), dateStamp),
                region), "s3"), "aws4_request");
        String signature = HexFormat.of().formatHex(hmac(signingKey, stringToSign));
        String authorization = "AWS4-HMAC-SHA256 Credential=" + accessKey + "/" + scope
                + ", SignedHeaders=" + signedHeaders + ", Signature=" + signature;
        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofHours(2))
                .header("Content-Type", contentType)
                .header("Content-Length", String.valueOf(size))
                .header("x-amz-content-sha256", "UNSIGNED-PAYLOAD")
                .header("x-amz-date", amzDate)
                .header("Authorization", authorization)
                .PUT(HttpRequest.BodyPublishers.ofInputStream(() -> in))
                .build();
        try {
            HttpResponse<String> response = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(10)).build()
                    .send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IOException("对象存储上传失败（HTTP " + response.statusCode()
                        + "），请检查 APP_S3_* 配置与桶权限");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("对象存储上传被中断，请重试");
        }
        String base = publicBaseUrl.isBlank() ? endpoint + "/" + bucket : publicBaseUrl;
        return base + "/" + key;
    }

    private String storeS3(byte[] bytes, String filename, String contentType) throws IOException {
        StringBuilder missing = new StringBuilder();
        if (endpoint.isBlank()) missing.append(" APP_S3_ENDPOINT");
        if (bucket.isBlank()) missing.append(" APP_S3_BUCKET");
        if (accessKey.isBlank()) missing.append(" APP_S3_ACCESS_KEY");
        if (secretKey.isBlank()) missing.append(" APP_S3_SECRET_KEY");
        if (missing.length() > 0) {
            throw new IllegalStateException(
                    "对象存储已开启（APP_STORAGE_TYPE=s3）但配置不全，缺少环境变量:" + missing
                            + "。请补齐后重启服务，或将 APP_STORAGE_TYPE 改回 local。");
        }
        String key = "uploads/" + filename;
        URI uri = URI.create(endpoint + "/" + bucket + "/" + key);
        String payloadHash = sha256Hex(bytes);
        ZonedDateTime now = ZonedDateTime.now(ZoneOffset.UTC);
        String amzDate = now.format(DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'"));
        String dateStamp = now.format(DateTimeFormatter.ofPattern("yyyyMMdd"));

        // SigV4 规范请求（path-style，兼容 R2/MinIO/S3）
        Map<String, String> headers = new TreeMap<>();
        headers.put("content-type", contentType);
        headers.put("host", uri.getHost() + (uri.getPort() > 0 ? ":" + uri.getPort() : ""));
        headers.put("x-amz-content-sha256", payloadHash);
        headers.put("x-amz-date", amzDate);
        StringBuilder canonicalHeaders = new StringBuilder();
        headers.forEach((k, v) -> canonicalHeaders.append(k).append(':').append(v.trim()).append('\n'));
        String signedHeaders = String.join(";", headers.keySet());
        String canonicalRequest = "PUT\n" + uri.getRawPath() + "\n\n"
                + canonicalHeaders + "\n" + signedHeaders + "\n" + payloadHash;
        String scope = dateStamp + "/" + region + "/s3/aws4_request";
        String stringToSign = "AWS4-HMAC-SHA256\n" + amzDate + "\n" + scope + "\n"
                + sha256Hex(canonicalRequest.getBytes(StandardCharsets.UTF_8));
        byte[] signingKey = hmac(hmac(hmac(hmac(
                ("AWS4" + secretKey).getBytes(StandardCharsets.UTF_8), dateStamp),
                region), "s3"), "aws4_request");
        String signature = HexFormat.of().formatHex(
                hmac(signingKey, stringToSign));
        String authorization = "AWS4-HMAC-SHA256 Credential=" + accessKey + "/" + scope
                + ", SignedHeaders=" + signedHeaders + ", Signature=" + signature;

        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(30))
                .header("Content-Type", contentType)
                .header("x-amz-content-sha256", payloadHash)
                .header("x-amz-date", amzDate)
                .header("Authorization", authorization)
                .PUT(HttpRequest.BodyPublishers.ofByteArray(bytes))
                .build();
        try {
            HttpResponse<String> response = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(10)).build()
                    .send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IOException("对象存储上传失败（HTTP " + response.statusCode()
                        + "），请检查 APP_S3_* 配置与桶权限");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("对象存储上传被中断，请重试");
        }
        String base = publicBaseUrl.isBlank() ? endpoint + "/" + bucket : publicBaseUrl;
        return base + "/" + key;
    }

    private static String trimSlash(String value) {
        if (value == null) return "";
        String v = value.trim();
        while (v.endsWith("/")) v = v.substring(0, v.length() - 1);
        return v;
    }

    private static String sha256Hex(byte[] data) throws IOException {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
        } catch (Exception e) {
            throw new IOException("SHA-256 计算失败", e);
        }
    }

    private static byte[] hmac(byte[] key, String data) throws IOException {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IOException("签名计算失败", e);
        }
    }
}
