package com.intellicore.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SecurityOverviewResponse {
    private long totalEvents;
    private long openEvents;
    private long investigatingEvents;
    private long resolvedEvents;
    private long criticalAndHighOpen;
    private long eventsLast24Hours;
    private Map<String, Long> eventsByType;
    private Map<String, Long> eventsBySeverity;
    private List<SecurityEventResponse> recentEvents;
}
