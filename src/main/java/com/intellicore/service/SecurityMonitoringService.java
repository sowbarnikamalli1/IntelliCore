package com.intellicore.service;

import com.intellicore.dto.request.UpdateSecurityEventStatusRequest;
import com.intellicore.dto.response.SecurityEventResponse;
import com.intellicore.dto.response.SecurityOverviewResponse;
import com.intellicore.entity.SecurityEvent;
import com.intellicore.exception.ResourceNotFoundException;
import com.intellicore.repository.SecurityEventRepository;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class SecurityMonitoringService {

    private final SecurityEventRepository securityEventRepository;
    private final AuditService auditService;
    private final MeterRegistry meterRegistry;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordEvent(
            SecurityEvent.EventType eventType,
            SecurityEvent.Severity severity,
            String sourceIp,
            String username,
            String apiName,
            String requestPath,
            String httpMethod,
            String description,
            String details) {
        try {
            SecurityEvent event = SecurityEvent.builder()
                    .eventType(eventType)
                    .severity(severity)
                    .status(SecurityEvent.EventStatus.OPEN)
                    .sourceIp(sourceIp)
                    .username(username)
                    .apiName(apiName)
                    .requestPath(truncate(requestPath, 1000))
                    .httpMethod(httpMethod)
                    .description(truncate(description, 1000))
                    .details(truncate(details, 2000))
                    .build();
            securityEventRepository.save(event);
            meterRegistry.counter("intellicore.security.events",
                    "type", eventType.name(),
                    "severity", severity.name()).increment();
        } catch (Exception ex) {
            log.error("Failed to record security event {}: {}", eventType, ex.getMessage());
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordAuthFailure(String usernameOrEmail, String sourceIp, String reason) {
        recordEvent(
                SecurityEvent.EventType.AUTH_FAILURE,
                SecurityEvent.Severity.LOW,
                sourceIp,
                usernameOrEmail,
                null,
                "/api/auth/login",
                "POST",
                "Failed authentication attempt for '" + usernameOrEmail + "'",
                reason
        );

        LocalDateTime windowStart = LocalDateTime.now().minusMinutes(15);
        long ipFailures = sourceIp != null
                ? securityEventRepository.countByEventTypeAndSourceIpAndCreatedAtAfter(
                        SecurityEvent.EventType.AUTH_FAILURE, sourceIp, windowStart)
                : 0;
        long userFailures = usernameOrEmail != null
                ? securityEventRepository.countByEventTypeAndUsernameAndCreatedAtAfter(
                        SecurityEvent.EventType.AUTH_FAILURE, usernameOrEmail, windowStart)
                : 0;

        long maxFailures = Math.max(ipFailures, userFailures);
        if (maxFailures >= 5) {
            SecurityEvent.Severity severity = maxFailures >= 10
                    ? SecurityEvent.Severity.CRITICAL
                    : SecurityEvent.Severity.HIGH;
            recordEvent(
                    SecurityEvent.EventType.REPEATED_AUTH_FAILURE,
                    severity,
                    sourceIp,
                    usernameOrEmail,
                    null,
                    "/api/auth/login",
                    "POST",
                    "Repeated authentication failures detected (" + maxFailures + " failures in 15 minutes)",
                    "Threshold exceeded for IP=" + sourceIp + ", username=" + usernameOrEmail
            );
        }
    }

    @Transactional(readOnly = true)
    public SecurityOverviewResponse getOverview() {
        long total = securityEventRepository.count();
        long open = securityEventRepository.countByStatus(SecurityEvent.EventStatus.OPEN);
        long investigating = securityEventRepository.countByStatus(SecurityEvent.EventStatus.INVESTIGATING);
        long resolved = securityEventRepository.countByStatus(SecurityEvent.EventStatus.RESOLVED);
        long criticalAndHighOpen = securityEventRepository.count((root, query, cb) -> cb.and(
                cb.equal(root.get("status"), SecurityEvent.EventStatus.OPEN),
                root.get("severity").in(SecurityEvent.Severity.HIGH, SecurityEvent.Severity.CRITICAL)
        ));
        long last24h = securityEventRepository.countSince(LocalDateTime.now().minusHours(24));

        Map<String, Long> byType = new LinkedHashMap<>();
        for (Object[] row : securityEventRepository.countGroupedByType()) {
            byType.put(String.valueOf(row[0]), ((Number) row[1]).longValue());
        }

        Map<String, Long> bySeverity = new LinkedHashMap<>();
        for (Object[] row : securityEventRepository.countGroupedBySeverity()) {
            bySeverity.put(String.valueOf(row[0]), ((Number) row[1]).longValue());
        }

        List<SecurityEventResponse> recent = securityEventRepository.findTop10ByOrderByCreatedAtDesc()
                .stream()
                .map(this::toResponse)
                .toList();

        return SecurityOverviewResponse.builder()
                .totalEvents(total)
                .openEvents(open)
                .investigatingEvents(investigating)
                .resolvedEvents(resolved)
                .criticalAndHighOpen(criticalAndHighOpen)
                .eventsLast24Hours(last24h)
                .eventsByType(byType)
                .eventsBySeverity(bySeverity)
                .recentEvents(recent)
                .build();
    }

    @Transactional(readOnly = true)
    public Page<SecurityEventResponse> getEvents(
            SecurityEvent.EventType type,
            SecurityEvent.Severity severity,
            SecurityEvent.EventStatus status,
            String search,
            int page,
            int size) {

        Specification<SecurityEvent> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (type != null) {
                predicates.add(cb.equal(root.get("eventType"), type));
            }
            if (severity != null) {
                predicates.add(cb.equal(root.get("severity"), severity));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("description")), pattern),
                        cb.like(cb.lower(cb.coalesce(root.get("username"), "")), pattern),
                        cb.like(cb.lower(cb.coalesce(root.get("sourceIp"), "")), pattern),
                        cb.like(cb.lower(cb.coalesce(root.get("apiName"), "")), pattern),
                        cb.like(cb.lower(cb.coalesce(root.get("requestPath"), "")), pattern)
                ));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return securityEventRepository.findAll(spec, pageable).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public SecurityEventResponse getEventById(Long id) {
        SecurityEvent event = securityEventRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("SecurityEvent", id));
        return toResponse(event);
    }

    @Transactional
    public SecurityEventResponse updateStatus(Long id, UpdateSecurityEventStatusRequest request) {
        SecurityEvent event = securityEventRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("SecurityEvent", id));

        String actor = SecurityContextHolder.getContext().getAuthentication() != null
                ? SecurityContextHolder.getContext().getAuthentication().getName()
                : "system";

        event.setStatus(request.getStatus());
        if (request.getStatus() == SecurityEvent.EventStatus.RESOLVED
                || request.getStatus() == SecurityEvent.EventStatus.DISMISSED) {
            event.setResolvedBy(actor);
            event.setResolvedAt(LocalDateTime.now());
        } else {
            event.setResolvedBy(null);
            event.setResolvedAt(null);
        }
        if (request.getNotes() != null && !request.getNotes().isBlank()) {
            String existing = event.getDetails() != null ? event.getDetails() + "\n" : "";
            event.setDetails(truncate(existing + "[" + actor + "] " + request.getNotes().trim(), 2000));
        }

        SecurityEvent saved = securityEventRepository.save(event);
        auditService.log("SECURITY_EVENT_UPDATED", "SecurityEvent", saved.getId(),
                "Security event #" + saved.getId() + " marked " + saved.getStatus(), null, true);

        return toResponse(saved);
    }

    public SecurityEventResponse toResponse(SecurityEvent e) {
        return SecurityEventResponse.builder()
                .id(e.getId())
                .eventType(e.getEventType())
                .severity(e.getSeverity())
                .status(e.getStatus())
                .sourceIp(e.getSourceIp())
                .username(e.getUsername())
                .apiName(e.getApiName())
                .requestPath(e.getRequestPath())
                .httpMethod(e.getHttpMethod())
                .description(e.getDescription())
                .details(e.getDetails())
                .resolvedBy(e.getResolvedBy())
                .resolvedAt(e.getResolvedAt())
                .createdAt(e.getCreatedAt())
                .build();
    }

    private String truncate(String s, int maxLen) {
        if (s == null) return null;
        return s.length() > maxLen ? s.substring(0, maxLen) : s;
    }
}
