package com.intellicore.service;

import com.intellicore.dto.request.CreateUserRequest;
import com.intellicore.dto.request.UpdateUserRequest;
import com.intellicore.dto.response.UserResponse;
import com.intellicore.entity.Role;
import com.intellicore.entity.User;
import com.intellicore.exception.BadRequestException;
import com.intellicore.exception.ConflictException;
import com.intellicore.exception.ForbiddenException;
import com.intellicore.exception.ResourceNotFoundException;
import com.intellicore.repository.*;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Service for user profile and admin user management operations.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class UserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final ApiKeyRepository apiKeyRepository;
    private final ApiDefinitionRepository apiDefinitionRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthService authService;
    private final AuditService auditService;

    @Transactional(readOnly = true)
    public UserResponse getCurrentUser() {
        return authService.mapToUserResponse(getCurrentUserEntity());
    }

    @Transactional
    public UserResponse updateCurrentProfile(UpdateUserRequest request) {
        User current = getCurrentUserEntity();
        applyEmailAndName(current, request.getEmail(), request.getFullName());
        User saved = userRepository.save(current);
        auditService.log("PROFILE_UPDATED", "User", saved.getId(),
                "User updated own profile: " + saved.getUsername(), null, true);
        return authService.mapToUserResponse(saved);
    }

    @Transactional(readOnly = true)
    public Page<UserResponse> getUsers(String search, String role, Boolean active, int page, int size) {
        Specification<User> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("username")), pattern),
                        cb.like(cb.lower(root.get("email")), pattern),
                        cb.like(cb.lower(cb.coalesce(root.get("fullName"), "")), pattern)
                ));
            }
            if (active != null) {
                predicates.add(cb.equal(root.get("active"), active));
            }
            if (role != null && !role.isBlank()) {
                String normalizedRole = role.startsWith("ROLE_") ? role.toUpperCase() : "ROLE_" + role.toUpperCase();
                try {
                    Role.RoleName roleEnum = Role.RoleName.valueOf(normalizedRole);
                    Join<User, Role> roleJoin = root.join("roles");
                    predicates.add(cb.equal(roleJoin.get("name"), roleEnum));
                    query.distinct(true);
                } catch (IllegalArgumentException ignored) {
                    predicates.add(cb.disjunction());
                }
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return userRepository.findAll(spec, pageable).map(authService::mapToUserResponse);
    }

    @Transactional(readOnly = true)
    public UserResponse getUserById(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", id));
        return authService.mapToUserResponse(user);
    }

    @Transactional
    public UserResponse createUser(CreateUserRequest request) {
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new ConflictException("Username '" + request.getUsername() + "' is already taken");
        }
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new ConflictException("Email '" + request.getEmail() + "' is already registered");
        }

        Set<Role> assignedRoles = resolveRoles(request.getRoles());
        if (assignedRoles.isEmpty()) {
            Role dev = roleRepository.findByName(Role.RoleName.ROLE_DEVELOPER)
                    .orElseThrow(() -> new IllegalStateException("ROLE_DEVELOPER missing"));
            assignedRoles.add(dev);
        }

        User user = User.builder()
                .username(request.getUsername().trim())
                .email(request.getEmail().trim())
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .fullName(request.getFullName())
                .active(request.isActive())
                .roles(assignedRoles)
                .build();

        User saved = userRepository.save(user);
        auditService.log("USER_CREATED", "User", saved.getId(),
                "Admin created user: " + saved.getUsername() + " with roles " +
                        saved.getRoles().stream().map(r -> r.getName().name()).toList(),
                null, true);
        return authService.mapToUserResponse(saved);
    }

    @Transactional
    public UserResponse updateUser(Long id, UpdateUserRequest request) {
        User actor = getCurrentUserEntity();
        User target = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", id));

        boolean isAdmin = hasAdminRole(actor);
        boolean isSelf = actor.getId().equals(target.getId());

        if (!isAdmin && !isSelf) {
            throw new ForbiddenException("You do not have permission to update another user's profile");
        }

        applyEmailAndName(target, request.getEmail(), request.getFullName());

        if (request.getActive() != null) {
            if (!isAdmin) {
                throw new ForbiddenException("Only administrators can change account status");
            }
            if (isSelf && !request.getActive()) {
                throw new BadRequestException("You cannot deactivate your own active session");
            }
            target.setActive(request.getActive());
            if (!request.getActive()) {
                refreshTokenRepository.revokeAllByUser(target);
            }
        }

        if (request.getRoles() != null && !request.getRoles().isEmpty()) {
            if (!isAdmin) {
                throw new ForbiddenException("Only administrators can assign roles");
            }
            Set<Role> newRoles = resolveRoles(request.getRoles());
            if (isSelf && newRoles.stream().noneMatch(r -> r.getName() == Role.RoleName.ROLE_ADMIN)) {
                throw new BadRequestException("You cannot remove your own ADMIN role");
            }
            target.setRoles(newRoles);
            auditService.log("ROLE_CHANGED", "User", target.getId(),
                    "Roles updated for " + target.getUsername() + " to " +
                            newRoles.stream().map(r -> r.getName().name()).toList(),
                    null, true);
        }

        if (request.getNewPassword() != null && !request.getNewPassword().isBlank()) {
            if (!isAdmin) {
                throw new ForbiddenException("Use /api/auth/change-password to change your own password");
            }
            target.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
            refreshTokenRepository.revokeAllByUser(target);
            auditService.log("PASSWORD_RESET_BY_ADMIN", "User", target.getId(),
                    "Admin reset password for user: " + target.getUsername(), null, true);
        }

        User saved = userRepository.save(target);
        auditService.log("USER_UPDATED", "User", saved.getId(),
                "User updated: " + saved.getUsername(), null, true);
        return authService.mapToUserResponse(saved);
    }

    @Transactional
    public UserResponse updateStatus(Long id, boolean active) {
        User actor = getCurrentUserEntity();
        User target = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", id));

        if (actor.getId().equals(target.getId()) && !active) {
            throw new BadRequestException("You cannot deactivate your own account");
        }

        target.setActive(active);
        if (!active) {
            refreshTokenRepository.revokeAllByUser(target);
        }
        User saved = userRepository.save(target);
        auditService.log(active ? "USER_ACTIVATED" : "USER_DEACTIVATED", "User", saved.getId(),
                "Account " + (active ? "enabled" : "disabled") + ": " + saved.getUsername(), null, true);
        return authService.mapToUserResponse(saved);
    }

    @Transactional
    public UserResponse updateRoles(Long id, Set<String> roleNames) {
        User actor = getCurrentUserEntity();
        User target = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", id));

        Set<Role> newRoles = resolveRoles(roleNames);
        if (newRoles.isEmpty()) {
            throw new BadRequestException("At least one valid role is required");
        }
        if (actor.getId().equals(target.getId()) &&
                newRoles.stream().noneMatch(r -> r.getName() == Role.RoleName.ROLE_ADMIN)) {
            throw new BadRequestException("You cannot remove your own ADMIN role");
        }

        target.setRoles(newRoles);
        User saved = userRepository.save(target);
        auditService.log("ROLE_CHANGED", "User", saved.getId(),
                "Roles updated for " + saved.getUsername() + ": " +
                        newRoles.stream().map(r -> r.getName().name()).toList(),
                null, true);
        return authService.mapToUserResponse(saved);
    }

    @Transactional
    public void deleteUser(Long id) {
        User actor = getCurrentUserEntity();
        User target = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", id));

        if (actor.getId().equals(target.getId())) {
            throw new BadRequestException("You cannot delete your own account");
        }

        refreshTokenRepository.revokeAllByUser(target);
        var userKeys = apiKeyRepository.findByOwner(target);
        if (!userKeys.isEmpty()) {
            apiKeyRepository.deleteAll(userKeys);
        }
        apiDefinitionRepository.findAll().stream()
                .filter(api -> api.getCreatedBy() != null && api.getCreatedBy().getId().equals(id))
                .forEach(api -> {
                    api.setCreatedBy(null);
                    apiDefinitionRepository.save(api);
                });

        String username = target.getUsername();
        userRepository.delete(target);
        auditService.log("USER_DELETED", "User", id,
                "Admin deleted user: " + username, null, true);
    }

    private void applyEmailAndName(User user, String email, String fullName) {
        if (email != null && !email.isBlank() && !email.equalsIgnoreCase(user.getEmail())) {
            if (userRepository.existsByEmail(email.trim())) {
                throw new ConflictException("Email '" + email + "' is already in use");
            }
            user.setEmail(email.trim());
        }
        if (fullName != null) {
            user.setFullName(fullName.trim());
        }
    }

    private Set<Role> resolveRoles(Set<String> roleNames) {
        Set<Role> roles = new HashSet<>();
        if (roleNames == null) return roles;
        for (String name : roleNames) {
            if (name == null || name.isBlank()) continue;
            String normalized = name.trim().toUpperCase();
            if (!normalized.startsWith("ROLE_")) {
                normalized = "ROLE_" + normalized;
            }
            Role.RoleName roleEnum;
            try {
                roleEnum = Role.RoleName.valueOf(normalized);
            } catch (IllegalArgumentException e) {
                throw new BadRequestException("Unknown role: " + name);
            }
            Role role = roleRepository.findByName(roleEnum)
                    .orElseThrow(() -> new ResourceNotFoundException("Role not found: " + roleEnum));
            roles.add(role);
        }
        return roles;
    }

    private User getCurrentUserEntity() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));
    }

    private boolean hasAdminRole(User user) {
        return user.getRoles().stream()
                .anyMatch(r -> r.getName() == Role.RoleName.ROLE_ADMIN);
    }
}
