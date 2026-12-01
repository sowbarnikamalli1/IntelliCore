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
public class ApiKeyResponse {

    private Long id;
    private String label;
    private String keyPrefix;

    /**
     * The full raw API key — ONLY populated at creation or rotation time.
     * Null for all subsequent list/get requests.
     */
    private String rawKey;

    private boolean active;
    private boolean expired;
    private String ownerUsername;
    private Long apiDefinitionId;
    private String apiDefinitionName;
    private Integer rateLimitRpm;
    private LocalDateTime expiresAt;
    private LocalDateTime lastUsedAt;
    private LocalDateTime createdAt;
}
