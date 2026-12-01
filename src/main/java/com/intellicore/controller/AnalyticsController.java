package com.intellicore.controller;

import com.intellicore.dto.response.AnalyticsOverviewResponse;
import com.intellicore.dto.response.TrafficPointResponse;
import com.intellicore.service.AnalyticsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Analytics endpoints — database-backed traffic metrics and dashboard data.
 */
@RestController
@RequestMapping("/api/analytics")
@RequiredArgsConstructor
@Tag(name = "Analytics", description = "Traffic, latency, usage, and error analytics")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    @GetMapping("/overview")
    @Operation(summary = "Get comprehensive dashboard and analytics overview metrics")
    public ResponseEntity<AnalyticsOverviewResponse> getOverview() {
        return ResponseEntity.ok(analyticsService.getOverview());
    }

    @GetMapping("/traffic")
    @Operation(summary = "Get hourly traffic time-series data for charts")
    public ResponseEntity<List<TrafficPointResponse>> getTraffic(
            @RequestParam(defaultValue = "24") int hours) {
        return ResponseEntity.ok(analyticsService.getTrafficPerHour(hours));
    }

    @GetMapping("/top-apis")
    @Operation(summary = "Get top APIs by traffic in the last N days")
    public ResponseEntity<List<AnalyticsOverviewResponse.ApiTrafficItem>> getTopApis(
            @RequestParam(defaultValue = "7") int days) {
        return ResponseEntity.ok(analyticsService.getTopApisByTraffic(days));
    }

    @GetMapping("/errors")
    @Operation(summary = "Alias for top APIs and error breakdown in the last N days")
    public ResponseEntity<List<AnalyticsOverviewResponse.ApiTrafficItem>> getErrors(
            @RequestParam(defaultValue = "7") int days) {
        return ResponseEntity.ok(analyticsService.getTopApisByTraffic(days));
    }
}
