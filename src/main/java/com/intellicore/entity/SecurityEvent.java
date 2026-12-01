package com.intellicore.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * SecurityEvent entity — tracks security incidents, anomalies, and policy violations.
 */
@Entity
@Table(name = "security_events", indexes = {
        @Index(name = "idx_sec_event_type", columnList = "event_type"),
        @Index(name = "idx_sec_event_severity", columnList = "severity"),
        @Index(name = "idx_sec_event_status", columnList = "status"),
        @Index(name = "idx_sec_event_created_at", columnList = "created_at"),
        @Index(name = "idx_sec_event_source_ip", columnList = "source_ip")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SecurityEvent {

    public enum EventType {
        AUTH_FAILURE,
        REPEATED_AUTH_FAILURE,
        UNAUTHORIZED_ACCESS,
        INVALID_API_KEY,
        RATE_LIMIT_VIOLATION,
        SUSPICIOUS_REQUEST,
        SSRF_ATTEMPT,
        ACCOUNT_DISABLED_LOGIN
    }

    public enum Severity {
        LOW,
        MEDIUM,
        HIGH,
        CRITICAL
    }

    public enum EventStatus {
        OPEN,
        INVESTIGATING,
        RESOLVED,
        DISMISSED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 50)
    private EventType eventType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Severity severity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private EventStatus status = EventStatus.OPEN;

    @Column(name = "source_ip", length = 50)
    private String sourceIp;

    @Column(length = 100)
    private String username;

    @Column(name = "api_name", length = 100)
    private String apiName;

    @Column(name = "request_path", length = 1000)
    private String requestPath;

    @Column(name = "http_method", length = 10)
    private String httpMethod;

    @Column(nullable = false, length = 1000)
    private String description;

    @Column(length = 2000)
    private String details;

    @Column(name = "resolved_by", length = 100)
    private String resolvedBy;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
