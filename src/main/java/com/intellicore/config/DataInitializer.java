package com.intellicore.config;

import com.intellicore.entity.Role;
import com.intellicore.entity.User;
import com.intellicore.repository.RoleRepository;
import com.intellicore.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

/**
 * DataInitializer runs once on application startup.
 * Ensures all required Role records exist in the database.
 * Optionally bootstraps an initial admin account ONLY when explicitly
 * configured via environment variables (never hardcoded).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class DataInitializer implements CommandLineRunner {

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.initial-admin.username:}")
    private String initialAdminUsername;

    @Value("${app.initial-admin.email:}")
    private String initialAdminEmail;

    @Value("${app.initial-admin.password:}")
    private String initialAdminPassword;

    @Override
    @Transactional
    public void run(String... args) {
        for (Role.RoleName roleName : Role.RoleName.values()) {
            if (roleRepository.findByName(roleName).isEmpty()) {
                Role role = Role.builder().name(roleName).build();
                roleRepository.save(role);
                log.info("Created role: {}", roleName);
            }
        }
        log.info("Role initialization complete. Total roles: {}", roleRepository.count());

        if (!initialAdminUsername.isBlank()
                && !initialAdminEmail.isBlank()
                && !initialAdminPassword.isBlank()
                && !userRepository.existsByUsername(initialAdminUsername)
                && !userRepository.existsByEmail(initialAdminEmail)) {
            Role adminRole = roleRepository.findByName(Role.RoleName.ROLE_ADMIN)
                    .orElseThrow(() -> new IllegalStateException("ROLE_ADMIN missing"));
            User admin = User.builder()
                    .username(initialAdminUsername.trim())
                    .email(initialAdminEmail.trim())
                    .passwordHash(passwordEncoder.encode(initialAdminPassword))
                    .fullName("Platform Administrator")
                    .active(true)
                    .roles(Set.of(adminRole))
                    .build();
            userRepository.save(admin);
            log.info("Bootstrapped initial admin user '{}' from environment configuration", admin.getUsername());
        }
    }
}
