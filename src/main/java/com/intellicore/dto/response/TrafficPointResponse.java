package com.intellicore.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TrafficPointResponse {
    private String timestamp;
    private long totalRequests;
    private long successCount;
    private long errorCount;
    private double avgLatencyMs;
}
