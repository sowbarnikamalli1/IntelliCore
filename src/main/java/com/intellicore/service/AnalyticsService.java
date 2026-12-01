package com.intellicore.service;

import com.intellicore.dto.response.AnalyticsOverviewResponse;
import com.intellicore.dto.response.ApiRequestLogResponse;
import com.intellicore.dto.response.TrafficPointResponse;
import com.intellicore.entity.ApiRequestLog;
import com.intellicore.entity.SecurityEvent;
import com.intellicore.repository.ApiDefinitionRepository;
import com.intellicore.repository.ApiKeyRepository;
import com.intellicore.repository.ApiRequestLogRepository;
import com.intellicore.repository.SecurityEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Database-backed analytics service for traffic, latency, error rate, and usage metrics.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AnalyticsService {

    private final ApiRequestLogRepository requestLogRepository;
    private final ApiDefinitionRepository apiDefinitionRepository;
    private final ApiKeyRepository apiKeyRepository;
    private final SecurityEventRepository securityEventRepository;
    private final RequestLogService requestLogService;

    @Transactional(readOnly = true)
    public AnalyticsOverviewResponse getOverview() {
        LocalDateTime startOfToday = LocalDateTime.now().withHour(0).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime sevenDaysAgo = LocalDateTime.now().minusDays(7);

        long totalAll = requestLogRepository.count();
        long successfulAll = requestLogRepository.countAllSuccessful();
        long failedAll = requestLogRepository.countAllFailed();

        long totalToday = requestLogRepository.countSince(startOfToday);
        long successfulToday = requestLogRepository.countSuccessfulSince(startOfToday);
        long total7Days = requestLogRepository.countSince(sevenDaysAgo);
        long suspiciousToday = requestLogRepository.countSuspiciousSince(startOfToday);
        long errorsToday = requestLogRepository.countErrorsSince(startOfToday);

        double errorRate = totalAll > 0 ? (double) failedAll / totalAll * 100.0 : 0.0;
        Double avgResponseTime = requestLogRepository.avgDurationMsAll();

        List<AnalyticsOverviewResponse.ApiTrafficItem> topApis = getTopApisByTraffic(7).stream()
                .limit(5)
                .toList();

        List<AnalyticsOverviewResponse.MethodBreakdownItem> methodBreakdown =
                requestLogRepository.countGroupedByMethod(sevenDaysAgo).stream()
                        .map(row -> AnalyticsOverviewResponse.MethodBreakdownItem.builder()
                                .method((String) row[0])
                                .count(((Number) row[1]).longValue())
                                .build())
                        .toList();

        List<AnalyticsOverviewResponse.UserUsageItem> usageByUser =
                requestLogRepository.countGroupedByUser(sevenDaysAgo).stream()
                        .limit(10)
                        .map(row -> AnalyticsOverviewResponse.UserUsageItem.builder()
                                .username((String) row[0])
                                .requestCount(((Number) row[1]).longValue())
                                .errorCount(row[2] != null ? ((Number) row[2]).longValue() : 0L)
                                .build())
                        .toList();

        List<ApiRequestLogResponse> recentActivity = requestLogRepository.findTop10ByOrderByCreatedAtDesc()
                .stream()
                .map(requestLogService::toResponse)
                .toList();

        return AnalyticsOverviewResponse.builder()
                .totalRequests(totalAll)
                .successfulRequests(successfulAll)
                .failedRequests(failedAll)
                .totalRequestsToday(totalToday)
                .successfulRequestsToday(successfulToday)
                .totalRequests7Days(total7Days)
                .suspiciousRequestsToday(suspiciousToday)
                .errorCountToday(errorsToday)
                .errorRatePercent(Math.round(errorRate * 100.0) / 100.0)
                .avgResponseTimeMs(avgResponseTime != null ? Math.round(avgResponseTime * 100.0) / 100.0 : 0.0)
                .activeApiCount(apiDefinitionRepository.countByActiveTrue())
                .totalApiCount(apiDefinitionRepository.count())
                .activeKeyCount(apiKeyRepository.countByActiveTrue())
                .openSecurityEvents(securityEventRepository.countByStatus(SecurityEvent.EventStatus.OPEN))
                .topApis(topApis)
                .methodBreakdown(methodBreakdown)
                .usageByUser(usageByUser)
                .recentActivity(recentActivity)
                .build();
    }

    @Transactional(readOnly = true)
    public List<TrafficPointResponse> getTrafficPerHour(int hours) {
        int clampedHours = Math.max(1, Math.min(hours, 24 * 30));
        LocalDateTime since = LocalDateTime.now().minusHours(clampedHours);
        List<ApiRequestLog> logs = requestLogRepository.findAllSinceOrderByCreatedAtAsc(since);

        Map<LocalDateTime, BucketAccumulator> buckets = new TreeMap<>();
        for (ApiRequestLog entry : logs) {
            if (entry.getCreatedAt() == null) continue;
            LocalDateTime hourKey = entry.getCreatedAt().truncatedTo(ChronoUnit.HOURS);
            BucketAccumulator acc = buckets.computeIfAbsent(hourKey, k -> new BucketAccumulator());
            acc.total++;
            if (entry.getStatusCode() != null && entry.getStatusCode() >= 400) {
                acc.errors++;
            } else {
                acc.success++;
            }
            if (entry.getDurationMs() != null) {
                acc.durationSum += entry.getDurationMs();
                acc.durationCount++;
            }
        }

        List<TrafficPointResponse> result = new ArrayList<>();
        buckets.forEach((time, acc) -> result.add(TrafficPointResponse.builder()
                .timestamp(time.toString())
                .totalRequests(acc.total)
                .successCount(acc.success)
                .errorCount(acc.errors)
                .avgLatencyMs(acc.durationCount > 0
                        ? Math.round(((double) acc.durationSum / acc.durationCount) * 100.0) / 100.0
                        : 0.0)
                .build()));
        return result;
    }

    @Transactional(readOnly = true)
    public List<AnalyticsOverviewResponse.ApiTrafficItem> getTopApisByTraffic(int days) {
        LocalDateTime since = LocalDateTime.now().minusDays(Math.max(1, days));
        return requestLogRepository.countGroupedByApi(since).stream()
                .map(row -> AnalyticsOverviewResponse.ApiTrafficItem.builder()
                        .apiName((String) row[0])
                        .requestCount(((Number) row[1]).longValue())
                        .errorCount(row[2] != null ? ((Number) row[2]).longValue() : 0L)
                        .avgLatencyMs(row[3] != null ? Math.round(((Number) row[3]).doubleValue() * 100.0) / 100.0 : 0.0)
                        .build())
                .toList();
    }

    private static class BucketAccumulator {
        long total = 0;
        long success = 0;
        long errors = 0;
        long durationSum = 0;
        long durationCount = 0;
    }
}
