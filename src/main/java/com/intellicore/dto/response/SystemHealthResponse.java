package com.intellicore.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SystemHealthResponse {
    private String status;
    private String applicationStatus;
    private String databaseStatus;
    private String redisStatus;
    private String rateLimiterMode;
    private long uptimeSeconds;
    private long usedMemoryMb;
    private long maxMemoryMb;
    private int activeThreads;
    private Map<String, Object> components;
    private LocalDateTime checkedAt;
}
