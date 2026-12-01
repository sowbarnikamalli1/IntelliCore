package com.intellicore.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * ApiKey entity — stores hashed API keys issued to users.
 * The raw key is shown ONCE at creation and never stored.
 * Only the SHA-256 hash of the key is persisted here.
 */
@Entity
@Table(name = "api_keys", indexes = {
        @Index(name = "idx_api_key_hash", columnList = "key_hash", unique = true)
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ApiKey {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Descriptive label for this key, e.g. "Production Key" */
    @Column(nullable = false, length = 100)
    private String label;

    /**
     * SHA-256 hash of the actual API key.
     * Never store the raw key — only this hash is kept.
     */
    @Column(name = "key_hash", nullable = false, unique = true, length = 64)
    private String keyHash;

    /** Key prefix shown in UI for identification (first 8 chars), e.g. "ic_live_" */
    @Column(name = "key_prefix", length = 20)
    private String keyPrefix;

    /** User who owns this key */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User owner;

    /** API this key grants access to (null = all APIs the user owns) */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "api_definition_id")
    private ApiDefinition apiDefinition;

    /** Optional custom rate limit (requests/min) overriding API default */
    @Column(name = "rate_limit_rpm")
    private Integer rateLimitRpm;

    /** Whether this key is currently active */
    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    /** Optional expiration date — null means never expires */
    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    /** Last time this key was used */
    @Column(name = "last_used_at")
    private LocalDateTime lastUsedAt;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    /** Check if key is currently valid (active and not expired) */
    public boolean isValid() {
        if (!active) return false;
        if (expiresAt == null) return true;
        return LocalDateTime.now().isBefore(expiresAt);
    }
}
