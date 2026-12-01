package com.intellicore.dto.request;

import com.intellicore.entity.SecurityEvent;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class UpdateSecurityEventStatusRequest {

    @NotNull(message = "Status is required")
    private SecurityEvent.EventStatus status;

    private String notes;
}
