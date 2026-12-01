package com.intellicore.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApiRequestLogResponse {
    private Long id;
    private Long apiId;
    private String apiName;
    private Long userId;
    private String username;
    private Long apiKeyId;
    private String authMethod;
    private String method;
    private String path;
    private Integer statusCode;
    private Long durationMs;
    private String clientIp;
    private String userAgent;
    private boolean suspicious;
    private String suspiciousReason;
    private LocalDateTime createdAt;
}
