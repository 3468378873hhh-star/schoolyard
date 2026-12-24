package com.example.campusblog.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/file")
public class FileController {

    private static final String UPLOAD_DIR = "./uploads/";
    private static final String IMAGE_URL_PREFIX = "/uploads/";

    @PostMapping("/upload/avatar")
    public ResponseEntity<Map<String, Object>> uploadAvatar(@RequestParam("file") MultipartFile file) {
        Map<String, Object> result = new HashMap<>();
        
        if (file.isEmpty()) {
            result.put("success", false);
            result.put("message", "请选择要上传的文件");
            return ResponseEntity.ok(result);
        }

        if (file.getSize() > 5 * 1024 * 1024) {
            result.put("success", false);
            result.put("message", "文件大小不能超过5MB");
            return ResponseEntity.ok(result);
        }

        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null || 
            (!originalFilename.endsWith(".jpg") && !originalFilename.endsWith(".jpeg") && 
             !originalFilename.endsWith(".png") && !originalFilename.endsWith(".gif"))) {
            result.put("success", false);
            result.put("message", "只支持jpg、jpeg、png、gif格式的图片");
            return ResponseEntity.ok(result);
        }

        String extension = originalFilename.substring(originalFilename.lastIndexOf("."));
        String newFilename = UUID.randomUUID().toString() + extension;
        
        try {
            Path uploadPath = Paths.get(UPLOAD_DIR);
            if (!Files.exists(uploadPath)) {
                Files.createDirectories(uploadPath);
            }
            
            Path filePath = uploadPath.resolve(newFilename);
            file.transferTo(filePath.toFile());
            
            String imageUrl = IMAGE_URL_PREFIX + newFilename;
            result.put("success", true);
            result.put("data", imageUrl);
        } catch (IOException e) {
            e.printStackTrace();
            result.put("success", false);
            result.put("message", "文件上传失败");
        }
        
        return ResponseEntity.ok(result);
    }

    @PostMapping("/upload/image")
    public ResponseEntity<Map<String, Object>> uploadImage(@RequestParam("file") MultipartFile file) {
        Map<String, Object> result = new HashMap<>();
        
        if (file.isEmpty()) {
            result.put("success", false);
            result.put("message", "请选择要上传的文件");
            return ResponseEntity.ok(result);
        }

        if (file.getSize() > 10 * 1024 * 1024) {
            result.put("success", false);
            result.put("message", "文件大小不能超过10MB");
            return ResponseEntity.ok(result);
        }

        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null || 
            (!originalFilename.endsWith(".jpg") && !originalFilename.endsWith(".jpeg") && 
             !originalFilename.endsWith(".png") && !originalFilename.endsWith(".gif") &&
             !originalFilename.endsWith(".webp"))) {
            result.put("success", false);
            result.put("message", "只支持jpg、jpeg、png、gif、webp格式的图片");
            return ResponseEntity.ok(result);
        }

        String extension = originalFilename.substring(originalFilename.lastIndexOf("."));
        String newFilename = UUID.randomUUID().toString() + extension;
        
        try {
            Path uploadPath = Paths.get(UPLOAD_DIR);
            if (!Files.exists(uploadPath)) {
                Files.createDirectories(uploadPath);
            }
            
            Path filePath = uploadPath.resolve(newFilename);
            file.transferTo(filePath.toFile());
            
            String imageUrl = IMAGE_URL_PREFIX + newFilename;
            result.put("success", true);
            result.put("data", imageUrl);
        } catch (IOException e) {
            e.printStackTrace();
            result.put("success", false);
            result.put("message", "文件上传失败");
        }
        
        return ResponseEntity.ok(result);
    }
}