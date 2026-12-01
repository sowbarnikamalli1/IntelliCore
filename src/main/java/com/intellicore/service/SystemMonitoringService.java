package com.intellicore.service;

import com.intellicore.dto.response.SystemHealthResponse;
import com.intellicore.monitoring.RedisHealthIndicator;
import com.intellicore.ratelimit.RateLimiterService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthComponent;
import org.springframework.boot.actuate.health.HealthEndpoint;
import org.springframework.boot.actuate.health.SystemHealth;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.lang.management.ManagementFactory;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SystemMonitoringService {

    private final DataSource dataSource;
    private final RedisHealthIndicator redisHealthIndicator;
    private final RateLimiterService rateLimiterService;
    private final HealthEndpoint healthEndpoint;

    public SystemHealthResponse getSystemHealth() {
        String dbStatus = checkDatabase();
        Health redisHealth = redisHealthIndicator.health();
        String redisStatus = redisHealth.getStatus().getCode();

        String overallStatus;
        if ("DOWN".equals(dbStatus)) {
            overallStatus = "DOWN";
        } else if ("DEGRADED".equals(redisStatus) || "DOWN".equals(redisStatus)) {
            overallStatus = "DEGRADED";
        } else {
            overallStatus = "UP";
        }

        Runtime runtime = Runtime.getRuntime();
        long usedMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024);
        long maxMb = runtime.maxMemory() / (1024 * 1024);
        long uptimeSeconds = ManagementFactory.getRuntimeMXBean().getUptime() / 1000;
        int activeThreads = ManagementFactory.getThreadMXBean().getThreadCount();

        Map<String, Object> components = new LinkedHashMap<>();
        components.put("database", Map.of("status", dbStatus));
        components.put("redis", Map.of(
                "status", redisStatus,
                "details", redisHealth.getDetails()
        ));

        HealthComponent actuatorHealth = healthEndpoint.health();
        if (actuatorHealth instanceof SystemHealth sys) {
            components.put("actuatorStatus", sys.getStatus().getCode());
        }

        return SystemHealthResponse.builder()
                .status(overallStatus)
                .applicationStatus("UP")
                .databaseStatus(dbStatus)
                .redisStatus(redisStatus)
                .rateLimiterMode(rateLimiterService.getActiveMode())
                .uptimeSeconds(uptimeSeconds)
                .usedMemoryMb(usedMb)
                .maxMemoryMb(maxMb)
                .activeThreads(activeThreads)
                .components(components)
                .checkedAt(LocalDateTime.now())
                .build();
    }

    private String checkDatabase() {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT 1")) {
            ps.execute();
            return "UP";
        } catch (Exception e) {
            return "DOWN";
        }
    }
}
