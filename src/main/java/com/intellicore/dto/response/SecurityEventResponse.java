package com.intellicore.dto.response;

import com.intellicore.entity.SecurityEvent;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SecurityEventResponse {
    private Long id;
    private SecurityEvent.EventType eventType;
    private SecurityEvent.Severity severity;
    private SecurityEvent.EventStatus status;
    private String sourceIp;
    private String username;
    private String apiName;
    private String requestPath;
    private String httpMethod;
    private String description;
    private String details;
    private String resolvedBy;
    private LocalDateTime resolvedAt;
    private LocalDateTime createdAt;
}
