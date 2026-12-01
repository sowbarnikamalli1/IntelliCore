package com.intellicore.entity;

import jakarta.persistence.*;
import lombok.*;

/**
 * Role entity — defines authorization levels in the system.
 * Supported roles: ROLE_ADMIN, ROLE_DEVELOPER, ROLE_VIEWER
 */
@Entity
@Table(name = "roles")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Role {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Role name — must follow the Spring Security convention of ROLE_ prefix.
     * Examples: ROLE_ADMIN, ROLE_DEVELOPER, ROLE_VIEWER
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, unique = true, length = 30)
    private RoleName name;

    public enum RoleName {
        ROLE_ADMIN,
        ROLE_DEVELOPER,
        ROLE_VIEWER
    }
}
