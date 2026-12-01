package com.intellicore.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AnalyticsOverviewResponse {

    private long totalRequests;
    private long successfulRequests;
    private long failedRequests;
    private long totalRequestsToday;
    private long successfulRequestsToday;
    private long totalRequests7Days;
    private long suspiciousRequestsToday;
    private long errorCountToday;
    private double errorRatePercent;
    private double avgResponseTimeMs;
    private long activeApiCount;
    private long totalApiCount;
    private long activeKeyCount;
    private long openSecurityEvents;
    private List<ApiTrafficItem> topApis;
    private List<MethodBreakdownItem> methodBreakdown;
    private List<UserUsageItem> usageByUser;
    private List<ApiRequestLogResponse> recentActivity;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ApiTrafficItem {
        private String apiName;
        private long requestCount;
        private long errorCount;
        private double avgLatencyMs;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MethodBreakdownItem {
        private String method;
        private long count;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UserUsageItem {
        private String username;
        private long requestCount;
        private long errorCount;
    }
}
