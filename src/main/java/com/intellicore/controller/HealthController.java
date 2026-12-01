package com.intellicore.controller;

import com.intellicore.dto.response.SystemHealthResponse;
import com.intellicore.service.SystemMonitoringService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequiredArgsConstructor
@Tag(name = "System Monitoring", description = "Application, database, and Redis health diagnostics")
public class HealthController {

    private final SystemMonitoringService systemMonitoringService;

    @GetMapping("/api/health")
    @Operation(summary = "Public application health status")
    public ResponseEntity<Map<String, Object>> health() {
        SystemHealthResponse sys = systemMonitoringService.getSystemHealth();
        HttpStatus httpStatus = "DOWN".equals(sys.getStatus()) ? HttpStatus.SERVICE_UNAVAILABLE : HttpStatus.OK;
        return ResponseEntity.status(httpStatus).body(Map.of(
                "application", "IntelliCore",
                "status", sys.getStatus(),
                "database", sys.getDatabaseStatus(),
                "redis", sys.getRedisStatus(),
                "rateLimiterMode", sys.getRateLimiterMode(),
                "message", "Enterprise API Management Platform"
        ));
    }

    @GetMapping("/api/system/health")
    @Operation(summary = "Detailed system health and runtime metrics (authenticated)")
    public ResponseEntity<SystemHealthResponse> systemHealth() {
        return ResponseEntity.ok(systemMonitoringService.getSystemHealth());
    }
}
