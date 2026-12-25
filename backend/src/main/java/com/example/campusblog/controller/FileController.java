package com.example.campusblog.controller;

import com.example.campusblog.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 文件上传（头像/文章图片）。
 * v2.6.0 安全收紧：此前无需登录即可上传任意「改扩展名」文件；
 * 现在必须登录，且按文件头魔数校验真实图片类型，扩展名大小写不敏感并统一小写落盘。
 */
@RestController
@RequestMapping("/api/file")
public class FileController {

    private static final String UPLOAD_DIR = "./uploads/";
    private static final String IMAGE_URL_PREFIX = "/uploads/";

    private final AuthService authService;

    public FileController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/upload/avatar")
    public ResponseEntity<Map<String, Object>> uploadAvatar(
            @RequestParam("file") MultipartFile file, HttpServletRequest request) {
        return upload(file, request, 5L * 1024 * 1024, "文件大小不能超过5MB",
                Set.of(".jpg", ".jpeg", ".png", ".gif"),
                "只支持jpg、jpeg、png、gif格式的图片");
    }

    @PostMapping("/upload/image")
    public ResponseEntity<Map<String, Object>> uploadImage(
            @RequestParam("file") MultipartFile file, HttpServletRequest request) {
        return upload(file, request, 10L * 1024 * 1024, "文件大小不能超过10MB",
                Set.of(".jpg", ".jpeg", ".png", ".gif", ".webp"),
                "只支持jpg、jpeg、png、gif、webp格式的图片");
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
        if (!allowedExtensions.contains(extension) || !hasImageMagic(file, extension)) {
            result.put("success", false);
            result.put("message", typeMessage);
            return ResponseEntity.ok(result);
        }

        String newFilename = UUID.randomUUID() + extension;
        try {
            Path uploadPath = Paths.get(UPLOAD_DIR);
            if (!Files.exists(uploadPath)) {
                Files.createDirectories(uploadPath);
            }
            Path filePath = uploadPath.resolve(newFilename);
            file.transferTo(filePath.toFile());

            result.put("success", true);
            result.put("data", IMAGE_URL_PREFIX + newFilename);
        } catch (IOException e) {
            result.put("success", false);
            result.put("message", "文件上传失败");
        }
        return ResponseEntity.ok(result);
    }

    /** 按文件头魔数校验真实类型，防止把脚本/HTML 改扩展名冒充图片上传 */
    private boolean hasImageMagic(MultipartFile file, String extension) {
        byte[] head = new byte[12];
        int read;
        try (InputStream in = file.getInputStream()) {
            read = in.readNBytes(head, 0, head.length);
        } catch (IOException e) {
            return false;
        }
        if (read < 4) {
            return false;
        }
        return switch (extension) {
            case ".jpg", ".jpeg" -> (head[0] & 0xFF) == 0xFF && (head[1] & 0xFF) == 0xD8
                    && (head[2] & 0xFF) == 0xFF;
            case ".png" -> (head[0] & 0xFF) == 0x89 && head[1] == 'P'
                    && head[2] == 'N' && head[3] == 'G';
            case ".gif" -> head[0] == 'G' && head[1] == 'I' && head[2] == 'F'
                    && head[3] == '8';
            case ".webp" -> read >= 12 && head[0] == 'R' && head[1] == 'I'
                    && head[2] == 'F' && head[3] == 'F'
                    && head[8] == 'W' && head[9] == 'E' && head[10] == 'B' && head[11] == 'P';
            default -> false;
        };
    }
}
