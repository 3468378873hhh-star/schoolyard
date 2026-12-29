package com.example.campusblog.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 健康检查（v3.0.4 部署修复）：Render healthCheckPath 专用。
 *
 * <p>此前健康检查打 GET /api/category，该接口冷缓存时要查数据库；
 * 部署切换期新旧实例并存、Aiven 免费 MySQL 连接与响应都慢时，
 * 健康检查可能超时/500，导致新实例被判定不健康、部署回滚到旧实例
 * （表现为新数据已入库但新接口不生效）。本接口不查 DB、不依赖缓存，
 * Tomcat 能接受请求即返回 200；数据库可用性由业务接口与保活另行监控。</p>
 */
@RestController
public class HealthController {

    @GetMapping("/api/health")
    public ResponseEntity<Map<String, Object>> health() {
        return ResponseEntity.ok(Map.of("success", true, "status", "ok"));
    }
}
