package com.example.campusblog.controller;

import com.example.campusblog.service.AuthService;
import com.example.campusblog.service.StorageService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Semaphore;

/**
 * 文件上传（头像/文章封面与图片）。
 * v2.6.0：必须登录 + 魔数校验真实类型。
 * v2.7.0：存储抽象（local 默认 / S3 兼容对象存储，见 StorageService）；
 * 解码校验图片尺寸（单边 ≤8000px、总像素 ≤40MP，防解压炸弹）；
 * 前端已 Canvas 等比压缩（最长边 1600、质量 0.85）后再上传。
 * Render 免费档无持久盘：local 模式上传文件重启/重新部署后会丢失，
 * 响应 data.storage 如实标识，前端与 README 均有提示。
 */
@RestController
@RequestMapping("/api/file")
public class FileController {

    private static final int MAX_DIMENSION = 8000;
    private static final long MAX_PIXELS = 40_000_000L;
    // v3.0.7 本地视频上传：不设人为大小上限，2GB 为技术上限（multipart 同步）；流式落盘不进堆
    private static final long MAX_VIDEO_SIZE = 2L * 1024 * 1024 * 1024;
    private static final Semaphore VIDEO_UPLOAD_PERMIT = new Semaphore(1);

    private final AuthService authService;
    private final StorageService storageService;

    public FileController(AuthService authService, StorageService storageService) {
        this.authService = authService;
        this.storageService = storageService;
    }

    @PostMapping("/upload/avatar")
    public ResponseEntity<Map<String, Object>> uploadAvatar(
            @RequestParam("file") MultipartFile file, HttpServletRequest request) {
        return upload(file, request, 5L * 1024 * 1024, "文件大小不能超过5MB",
                Set.of(".jpg", ".jpeg", ".png", ".gif", ".webp"),
                "只支持jpg、jpeg、png、gif、webp格式的图片");
    }

    @PostMapping("/upload/image")
    public ResponseEntity<Map<String, Object>> uploadImage(
            @RequestParam("file") MultipartFile file, HttpServletRequest request) {
        return upload(file, request, 10L * 1024 * 1024, "文件大小不能超过10MB",
                Set.of(".jpg", ".jpeg", ".png", ".gif", ".webp"),
                "只支持jpg、jpeg、png、gif、webp格式的图片");
    }

    /**
     * 本地视频上传（v3.0.7）：登录 + 扩展名与魔数双校验（mp4/webm/mov）+ 2GB 技术上限（不设人为上限），流式落盘，
     * 走 StorageService 抽象（local 返回 /uploads/xxx，s3 返回对象存储 URL）。
     * 注意 Render 免费档 local 磁盘临时，重启/重新部署后文件丢失（storage 字段如实标识）。
     */
    @PostMapping("/upload/video")
    public ResponseEntity<Map<String, Object>> uploadVideo(
            @RequestParam("file") MultipartFile file, HttpServletRequest request) {
        Map<String, Object> result = new HashMap<>();
        if (authService.currentUser(request) == null) {
            result.put("success", false);
            result.put("message", "请先登录后再上传");
            return ResponseEntity.ok(result);
        }
        if (file.isEmpty()) {
            result.put("success", false);
            result.put("message", "请选择要上传的视频文件");
            return ResponseEntity.ok(result);
        }
        if (file.getSize() > MAX_VIDEO_SIZE) {
            result.put("success", false);
            result.put("message", "视频文件超过2GB技术上限，无法上传");
            return ResponseEntity.ok(result);
        }
        String originalFilename = file.getOriginalFilename();
        String extension = originalFilename == null ? ""
                : originalFilename.substring(
                        Math.max(0, originalFilename.lastIndexOf(".")))
                        .toLowerCase(Locale.ROOT);
        if (!Set.of(".mp4", ".webm", ".mov").contains(extension)) {
            result.put("success", false);
            result.put("message", "只支持 mp4、webm、mov 格式的视频");
            return ResponseEntity.ok(result);
        }
        if (!VIDEO_UPLOAD_PERMIT.tryAcquire()) {
            result.put("success", false);
            result.put("message", "已有视频正在上传处理中，请稍后再试");
            return ResponseEntity.ok(result);
        }
        try {
            byte[] head;
            try (java.io.InputStream in = file.getInputStream()) {
                head = in.readNBytes(16);
            }
            if (!hasVideoMagic(head, extension)) {
                result.put("success", false);
                result.put("message", "文件内容不是有效的 " + extension.substring(1) + " 视频，请换一个文件");
                return ResponseEntity.ok(result);
            }
            String newFilename = UUID.randomUUID() + extension;
            String url;
            try (java.io.InputStream in = file.getInputStream()) {
                url = storageService.storeStream(in, file.getSize(), newFilename,
                        videoContentType(extension));
            }
            result.put("success", true);
            result.put("data", url);
            result.put("storage", storageService.type());
            result.put("size", file.getSize());
        } catch (IllegalStateException e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        } catch (IOException e) {
            result.put("success", false);
            result.put("message", e.getMessage() == null ? "视频上传失败，请重试" : e.getMessage());
        } finally {
            VIDEO_UPLOAD_PERMIT.release();
        }
        return ResponseEntity.ok(result);
    }

    private String videoContentType(String extension) {
        return switch (extension) {
            case ".mp4" -> "video/mp4";
            case ".webm" -> "video/webm";
            case ".mov" -> "video/quicktime";
            default -> "application/octet-stream";
        };
    }

    /**
     * 视频魔数校验：mp4/mov 为 ISO BMFF，字节 4-7 为 ftyp、8-11 为品牌
     * （mov 品牌 qt 开头，mp4 为 isom/iso2/avc1/mp41/mp42 等，不接受 qt 冒充 mp4）；
     * webm 为 EBML 头 1A 45 DF A3。
     */
    static boolean hasVideoMagic(byte[] head, String extension) {
        if (head.length < 12) {
            return false;
        }
        return switch (extension) {
            case ".webm" -> (head[0] & 0xFF) == 0x1A && (head[1] & 0xFF) == 0x45
                    && (head[2] & 0xFF) == 0xDF && (head[3] & 0xFF) == 0xA3;
            case ".mp4", ".mov" -> {
                boolean ftyp = head[4] == 'f' && head[5] == 't' && head[6] == 'y' && head[7] == 'p';
                boolean qtBrand = head[8] == 'q' && head[9] == 't';
                yield ftyp && (".mov".equals(extension) ? qtBrand : !qtBrand);
            }
            default -> false;
        };
    }

    private ResponseEntity<Map<String, Object>> upload(MultipartFile file,
                                                       HttpServletRequest request,
                                                       long maxSize, String sizeMessage,
                                                       Set<String> allowedExtensions,
                                                       String typeMessage) {
        Map<String, Object> result = new HashMap<>();

        if (authService.currentUser(request) == null) {
            result.put("success", false);
            result.put("message", "请先登录后再上传");
            return ResponseEntity.ok(result);
        }
        if (file.isEmpty()) {
            result.put("success", false);
            result.put("message", "请选择要上传的文件");
            return ResponseEntity.ok(result);
        }
        if (file.getSize() > maxSize) {
            result.put("success", false);
            result.put("message", sizeMessage);
            return ResponseEntity.ok(result);
        }

        String originalFilename = file.getOriginalFilename();
        String extension = originalFilename == null ? ""
                : originalFilename.substring(
                        Math.max(0, originalFilename.lastIndexOf(".")))
                        .toLowerCase(Locale.ROOT);
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            result.put("success", false);
            result.put("message", "文件读取失败，请重试");
            return ResponseEntity.ok(result);
        }
        if (!allowedExtensions.contains(extension) || !hasImageMagic(bytes, extension)) {
            result.put("success", false);
            result.put("message", typeMessage);
            return ResponseEntity.ok(result);
        }
        // 解码尺寸校验：先读头信息拿宽高（不全量解码像素），超限拒绝，防解压炸弹
        int[] dims = imageDimensions(bytes, extension);
        if (dims == null) {
            result.put("success", false);
            result.put("message", "图片已损坏或无法识别，请换一张图片");
            return ResponseEntity.ok(result);
        }
        if (dims[0] > MAX_DIMENSION || dims[1] > MAX_DIMENSION
                || (long) dims[0] * dims[1] > MAX_PIXELS) {
            result.put("success", false);
            result.put("message", "图片尺寸过大（单边不超过8000像素、总像素不超过4000万），请压缩后再上传");
            return ResponseEntity.ok(result);
        }

        String newFilename = UUID.randomUUID() + extension;
        try {
            String url = storageService.store(bytes, newFilename, contentType(extension));
            result.put("success", true);
            // data 保持字符串 URL 兼容旧前端；storage 另字段如实标识 local/s3
            result.put("data", url);
            result.put("storage", storageService.type());
            result.put("width", dims[0]);
            result.put("height", dims[1]);
        } catch (IllegalStateException e) {
            // 对象存储配置不全：明确报错，不静默回退本地盘
            result.put("success", false);
            result.put("message", e.getMessage());
        } catch (IOException e) {
            result.put("success", false);
            result.put("message", e.getMessage() == null ? "文件上传失败" : e.getMessage());
        }
        return ResponseEntity.ok(result);
    }

    private String contentType(String extension) {
        return switch (extension) {
            case ".jpg", ".jpeg" -> "image/jpeg";
            case ".png" -> "image/png";
            case ".gif" -> "image/gif";
            case ".webp" -> "image/webp";
            default -> "application/octet-stream";
        };
    }

    /** 按文件头魔数校验真实类型，防止把脚本/HTML 改扩展名冒充图片上传 */
    private boolean hasImageMagic(byte[] head, String extension) {
        if (head.length < 4) {
            return false;
        }
        return switch (extension) {
            case ".jpg", ".jpeg" -> (head[0] & 0xFF) == 0xFF && (head[1] & 0xFF) == 0xD8
                    && (head[2] & 0xFF) == 0xFF;
            case ".png" -> (head[0] & 0xFF) == 0x89 && head[1] == 'P'
                    && head[2] == 'N' && head[3] == 'G';
            case ".gif" -> head[0] == 'G' && head[1] == 'I' && head[2] == 'F'
                    && head[3] == '8';
            case ".webp" -> head.length >= 12 && head[0] == 'R' && head[1] == 'I'
                    && head[2] == 'F' && head[3] == 'F'
                    && head[8] == 'W' && head[9] == 'E' && head[10] == 'B' && head[11] == 'P';
            default -> false;
        };
    }

    /**
     * 读取图片宽高：jpg/png/gif 用 ImageIO 只读头（getWidth/getHeight 不解码像素），
     * webp JDK 无解码器，手工解析 VP8X/VP8L/VP8 帧头。无法识别返回 null。
     */
    static int[] imageDimensions(byte[] bytes, String extension) {
        if (".webp".equals(extension)) {
            return webpDimensions(bytes);
        }
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            if (in == null) {
                return null;
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) {
                return null;
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(in);
                int w = reader.getWidth(0);
                int h = reader.getHeight(0);
                // 尺寸合理时再全量解码一次确认像素数据完整（截断文件在此暴露）
                if (w > 0 && h > 0 && w <= MAX_DIMENSION && h <= MAX_DIMENSION
                        && (long) w * h <= MAX_PIXELS) {
                    BufferedImage img = reader.read(0);
                    if (img == null) {
                        return null;
                    }
                }
                return new int[]{w, h};
            } finally {
                reader.dispose();
            }
        } catch (Exception e) {
            return null;
        }
    }

    /** WebP 尺寸解析：VP8X（24 位宽高-1）/ VP8L（14 位打包）/ VP8 有损帧头 */
    static int[] webpDimensions(byte[] b) {
        try {
            if (b.length < 30) {
                return null;
            }
            String chunk = new String(b, 12, 4, java.nio.charset.StandardCharsets.US_ASCII);
            switch (chunk) {
                case "VP8X" -> {
                    int w = 1 + (b[24] & 0xFF) + ((b[25] & 0xFF) << 8) + ((b[26] & 0xFF) << 16);
                    int h = 1 + (b[27] & 0xFF) + ((b[28] & 0xFF) << 8) + ((b[29] & 0xFF) << 16);
                    return new int[]{w, h};
                }
                case "VP8L" -> {
                    // 签名字节 0x2F 后 14 位宽-1 + 14 位高-1（小端位流）
                    if ((b[20] & 0xFF) != 0x2F) {
                        return null;
                    }
                    int bits = (b[21] & 0xFF) | ((b[22] & 0xFF) << 8)
                            | ((b[23] & 0xFF) << 16) | ((b[24] & 0xFF) << 24);
                    int w = (bits & 0x3FFF) + 1;
                    int h = ((bits >> 14) & 0x3FFF) + 1;
                    return new int[]{w, h};
                }
                case "VP8 " -> {
                    // 帧标签 3 字节 + 魔数 9D 01 2A + 缩放/宽高各 14 位
                    if ((b[23] & 0xFF) != 0x9D || (b[24] & 0xFF) != 0x01
                            || (b[25] & 0xFF) != 0x2A) {
                        return null;
                    }
                    int w = ((b[26] & 0xFF) | ((b[27] & 0xFF) << 8)) & 0x3FFF;
                    int h = ((b[28] & 0xFF) | ((b[29] & 0xFF) << 8)) & 0x3FFF;
                    return new int[]{w, h};
                }
                default -> {
                    return null;
                }
            }
        } catch (Exception e) {
            return null;
        }
    }
}
