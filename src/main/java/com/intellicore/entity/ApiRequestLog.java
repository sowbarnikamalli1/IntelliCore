package com.intellicore.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * ApiRequestLog entity — records every request routed through the gateway.
 * Used for analytics, traffic monitoring, and security analysis.
 */
@Entity
@Table(name = "api_request_logs", indexes = {
        @Index(name = "idx_log_api_id", columnList = "api_definition_id"),
        @Index(name = "idx_log_user_id", columnList = "user_id"),
        @Index(name = "idx_log_created_at", columnList = "created_at"),
        @Index(name = "idx_log_status_code", columnList = "status_code")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ApiRequestLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** The API definition this request was routed to */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "api_definition_id")
    private ApiDefinition apiDefinition;

    /** User who made the request (null for API key auth) */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    /** HTTP method: GET, POST, PUT, DELETE */
    @Column(nullable = false, length = 10)
    private String method;

    /** Request path (sanitized) */
    @Column(nullable = false, length = 2000)
    private String path;

    /** HTTP response status code */
    @Column(name = "status_code")
    private Integer statusCode;

    /** Request duration in milliseconds */
    @Column(name = "duration_ms")
    private Long durationMs;

    /** Client IP address */
    @Column(name = "client_ip", length = 50)
    private String clientIp;

    /** User agent string (truncated) */
    @Column(name = "user_agent", length = 300)
    private String userAgent;

    /** Whether this request was flagged as suspicious */
    @Column(name = "is_suspicious", nullable = false)
    @Builder.Default
    private boolean suspicious = false;

    /** Reason it was flagged (if suspicious) */
    @Column(name = "suspicious_reason", length = 300)
    private String suspiciousReason;

    /** ID of the API key used (if authenticated via API key) */
    @Column(name = "api_key_id")
    private Long apiKeyId;

    /** Auth method used for gateway request: JWT, API_KEY, ANONYMOUS */
    @Column(name = "auth_method", length = 30)
    private String authMethod;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
