package com.intellicore.controller;

import com.intellicore.dto.request.UpdateSecurityEventStatusRequest;
import com.intellicore.dto.response.SecurityEventResponse;
import com.intellicore.dto.response.SecurityOverviewResponse;
import com.intellicore.entity.SecurityEvent;
import com.intellicore.service.SecurityMonitoringService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/security")
@RequiredArgsConstructor
@Tag(name = "Security Monitoring", description = "Threat detection, security events, and incident status management")
public class SecurityController {

    private final SecurityMonitoringService securityMonitoringService;

    @GetMapping("/overview")
    @Operation(summary = "Get security monitoring overview metrics and recent incidents")
    public ResponseEntity<SecurityOverviewResponse> getOverview() {
        return ResponseEntity.ok(securityMonitoringService.getOverview());
    }

    @GetMapping("/events")
    @Operation(summary = "Search and filter security events")
    public ResponseEntity<Page<SecurityEventResponse>> getEvents(
            @RequestParam(required = false) SecurityEvent.EventType type,
            @RequestParam(required = false) SecurityEvent.Severity severity,
            @RequestParam(required = false) SecurityEvent.EventStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(securityMonitoringService.getEvents(type, severity, status, search, page, size));
    }

    @GetMapping("/events/{id}")
    @Operation(summary = "Get security event details by ID")
    public ResponseEntity<SecurityEventResponse> getEvent(@PathVariable Long id) {
        return ResponseEntity.ok(securityMonitoringService.getEventById(id));
    }

    @PatchMapping("/events/{id}/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'DEVELOPER')")
    @Operation(summary = "Update security event investigation/resolution status")
    public ResponseEntity<SecurityEventResponse> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateSecurityEventStatusRequest request) {
        return ResponseEntity.ok(securityMonitoringService.updateStatus(id, request));
    }
}
