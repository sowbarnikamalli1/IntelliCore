package com.intellicore.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * ApiDefinition entity — represents a registered API endpoint or service
 * that IntelliCore manages and routes traffic through.
 */
@Entity
@Table(name = "api_definitions", indexes = {
        @Index(name = "idx_api_name", columnList = "name", unique = true)
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ApiDefinition {

    public enum AuthType {
        BOTH,
        JWT,
        API_KEY,
        NONE
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Short unique name used in gateway URLs, e.g. "weather-api" */
    @Column(nullable = false, unique = true, length = 100)
    private String name;

    /** Human-readable description */
    @Column(length = 500)
    private String description;

    /** The upstream base URL this API proxies to */
    @Column(name = "base_url", nullable = false, length = 500)
    private String baseUrl;

    /** Target upstream URL (defaults to baseUrl when not specified separately) */
    @Column(name = "target_url", length = 500)
    private String targetUrl;

    /** API version string, e.g. "v1", "v2" */
    @Column(length = 20)
    @Builder.Default
    private String version = "v1";

    /** Comma-separated allowed HTTP methods */
    @Column(name = "allowed_methods", length = 100)
    @Builder.Default
    private String allowedMethods = "GET,POST,PUT,DELETE,PATCH";

    /** Authentication mode enforced by the gateway for this API */
    @Enumerated(EnumType.STRING)
    @Column(name = "auth_type", length = 30)
    @Builder.Default
    private AuthType authType = AuthType.BOTH;

    /** Optional JSON array describing configured endpoints */
    @Column(name = "endpoint_config", columnDefinition = "TEXT")
    private String endpointConfig;

    /** Upstream request timeout in milliseconds */
    @Column(name = "timeout_ms")
    @Builder.Default
    private Integer timeoutMs = 10000;

    /** Whether this API is currently active and accepting traffic */
    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    /** Whether rate limiting is enabled for this API */
    @Column(name = "rate_limiting_enabled", nullable = false)
    @Builder.Default
    private boolean rateLimitingEnabled = true;

    /** Max requests per minute for this API (overrides global default) */
    @Column(name = "rate_limit_rpm")
    @Builder.Default
    private Integer rateLimitRpm = 60;

    /** User who created this API definition */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_user_id")
    private User createdBy;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public String resolveUpstreamUrl() {
        return (targetUrl != null && !targetUrl.isBlank()) ? targetUrl : baseUrl;
    }
}
