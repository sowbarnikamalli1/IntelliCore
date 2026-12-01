package com.intellicore.dto.request;

import com.intellicore.entity.ApiDefinition;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Request body for creating or updating an API definition.
 */
@Data
public class ApiDefinitionRequest {

    @NotBlank(message = "API name is required")
    @Size(min = 2, max = 100, message = "Name must be 2-100 characters")
    @Pattern(regexp = "^[a-zA-Z0-9_-]+$", message = "Name can only contain letters, numbers, hyphens and underscores")
    private String name;

    @Size(max = 500, message = "Description too long")
    private String description;

    @NotBlank(message = "Base URL is required")
    @Size(max = 500, message = "Base URL too long")
    private String baseUrl;

    @Size(max = 500, message = "Target URL too long")
    private String targetUrl;

    @Size(max = 20, message = "Version too long")
    private String version = "v1";

    @Size(max = 100, message = "Allowed methods string too long")
    private String allowedMethods = "GET,POST,PUT,DELETE,PATCH";

    private ApiDefinition.AuthType authType = ApiDefinition.AuthType.BOTH;

    private String endpointConfig;

    @Min(value = 500, message = "Timeout must be at least 500ms")
    @Max(value = 60000, message = "Timeout cannot exceed 60000ms")
    private Integer timeoutMs = 10000;

    private boolean active = true;

    private boolean rateLimitingEnabled = true;

    @Min(value = 1, message = "Rate limit must be at least 1 rpm")
    @Max(value = 100000, message = "Rate limit too high")
    private Integer rateLimitRpm = 60;
}
