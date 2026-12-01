package com.intellicore.dto.response;

import com.intellicore.entity.ApiDefinition;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApiDefinitionResponse {

    private Long id;
    private String name;
    private String description;
    private String baseUrl;
    private String targetUrl;
    private String gatewayUrl;
    private String version;
    private String allowedMethods;
    private ApiDefinition.AuthType authType;
    private String endpointConfig;
    private Integer timeoutMs;
    private boolean active;
    private boolean rateLimitingEnabled;
    private Integer rateLimitRpm;
    private String createdByUsername;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
