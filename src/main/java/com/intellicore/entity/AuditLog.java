package com.intellicore.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * AuditLog entity — records all significant user actions in the platform.
 * Used for compliance, security investigation, and change tracking.
 */
@Entity
@Table(name = "audit_logs", indexes = {
        @Index(name = "idx_audit_user_id", columnList = "user_id"),
        @Index(name = "idx_audit_action", columnList = "action"),
        @Index(name = "idx_audit_created_at", columnList = "created_at")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** User who performed the action (null for system events) */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    /** Short action code, e.g. "USER_LOGIN", "API_CREATED", "KEY_REVOKED" */
    @Column(nullable = false, length = 100)
    private String action;

    /** Entity type affected, e.g. "User", "ApiDefinition", "ApiKey" */
    @Column(name = "entity_type", length = 100)
    private String entityType;

    /** ID of the affected entity */
    @Column(name = "entity_id")
    private Long entityId;

    /** Human-readable description of the action */
    @Column(length = 1000)
    private String description;

    /** Client IP address */
    @Column(name = "client_ip", length = 50)
    private String clientIp;

    /** Whether the action was successful */
    @Column(nullable = false)
    @Builder.Default
    private boolean success = true;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
