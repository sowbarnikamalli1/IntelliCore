package com.intellicore.dto.request;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * Request body for creating a new API key.
 */
@Data
public class ApiKeyRequest {

    @NotBlank(message = "Label is required")
    @Size(min = 2, max = 100, message = "Label must be 2-100 characters")
    private String label;

    /** Optional: restrict key to a specific API */
    private Long apiDefinitionId;

    /** Optional: custom requests-per-minute override for this key */
    @Min(value = 1, message = "Rate limit must be at least 1 rpm")
    @Max(value = 100000, message = "Rate limit too high")
    private Integer rateLimitRpm;

    /** Optional: set an expiry date in the future */
    @Future(message = "Expiry date must be in the future")
    private LocalDateTime expiresAt;
}
