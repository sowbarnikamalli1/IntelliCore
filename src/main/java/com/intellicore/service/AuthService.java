
package com.intellicore.service;

import com.intellicore.dto.request.ChangePasswordRequest;
import com.intellicore.dto.request.LoginRequest;
import com.intellicore.dto.request.RefreshTokenRequest;
import com.intellicore.dto.request.RegisterRequest;
import com.intellicore.dto.response.AuthResponse;
import com.intellicore.dto.response.UserResponse;
import com.intellicore.entity.RefreshToken;
import com.intellicore.entity.Role;
import com.intellicore.entity.SecurityEvent;
import com.intellicore.entity.User;
import com.intellicore.exception.BadRequestException;
import com.intellicore.exception.ConflictException;
import com.intellicore.exception.ResourceNotFoundException;
import com.intellicore.repository.RefreshTokenRepository;
import com.intellicore.repository.RoleRepository;
import com.intellicore.repository.UserRepository;
import com.intellicore.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * AuthService handles user authentication, token rotation,
 * logout, registration, and password changes.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final AuthenticationManager authenticationManager;
    private final AuditService auditService;
    private final SecurityMonitoringService securityMonitoringService;

    /**
     * Register a new developer account.
     */
    @Transactional
    public AuthResponse register(RegisterRequest request, String clientIp) {

        if (userRepository.existsByUsername(request.getUsername())) {
            throw new ConflictException(
                    "Username '" + request.getUsername() + "' is already taken"
            );
        }

        if (userRepository.existsByEmail(request.getEmail())) {
            throw new ConflictException(
                    "Email '" + request.getEmail() + "' is already registered"
            );
        }

        Role developerRole = roleRepository.findByName(Role.RoleName.ROLE_DEVELOPER)
                .orElseThrow(() ->
                        new RuntimeException(
                                "ROLE_DEVELOPER not found — run DataInitializer"
                        )
                );

        User user = User.builder()
                .username(request.getUsername())
                .email(request.getEmail())
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .fullName(request.getFullName())
                .active(true)
                // Use a mutable collection for Hibernate.
                .roles(new HashSet<>(Set.of(developerRole)))
                .build();

        userRepository.save(user);

        log.info("New user registered: {}", user.getUsername());

        auditService.log(
                "USER_REGISTERED",
                "User",
                user.getId(),
                "New user registered: " + user.getUsername(),
                clientIp,
                true
        );

        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        request.getUsername(),
                        request.getPassword()
                )
        );

        SecurityContextHolder.getContext().setAuthentication(authentication);

        return buildAuthResponse(user);
    }

    /**
     * Authenticate an existing user.
     */
    @Transactional
    public AuthResponse login(LoginRequest request, String clientIp) {

        Authentication authentication;

        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            request.getUsernameOrEmail(),
                            request.getPassword()
                    )
            );

        } catch (DisabledException | LockedException ex) {

            auditService.log(
                    "USER_LOGIN_FAILED",
                    "User",
                    null,
                    "Disabled account login attempt: "
                            + request.getUsernameOrEmail(),
                    clientIp,
                    false
            );

            securityMonitoringService.recordEvent(
                    SecurityEvent.EventType.ACCOUNT_DISABLED_LOGIN,
                    SecurityEvent.Severity.MEDIUM,
                    clientIp,
                    request.getUsernameOrEmail(),
                    null,
                    "/api/auth/login",
                    "POST",
                    "Login attempted on disabled account: "
                            + request.getUsernameOrEmail(),
                    ex.getMessage()
            );

            throw ex;

        } catch (AuthenticationException ex) {

            auditService.log(
                    "USER_LOGIN_FAILED",
                    "User",
                    null,
                    "Failed login attempt for: "
                            + request.getUsernameOrEmail(),
                    clientIp,
                    false
            );

            securityMonitoringService.recordAuthFailure(
                    request.getUsernameOrEmail(),
                    clientIp,
                    ex.getMessage()
            );

            throw ex;
        }

        SecurityContextHolder.getContext().setAuthentication(authentication);

        User user = userRepository.findByUsername(authentication.getName())
                .or(() -> userRepository.findByEmail(authentication.getName()))
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found")
                );

        auditService.log(
                "USER_LOGIN",
                "User",
                user.getId(),
                "User logged in: " + user.getUsername(),
                clientIp,
                true
        );

        return buildAuthResponse(user);
    }

    /**
     * Refresh access token and rotate refresh token.
     */
    @Transactional
    public AuthResponse refreshToken(RefreshTokenRequest request) {

        String tokenHash = hashToken(request.getRefreshToken());

        RefreshToken refreshToken = refreshTokenRepository
                .findByTokenHash(tokenHash)
                .orElseThrow(() ->
                        new BadRequestException("Invalid refresh token")
                );

        if (!refreshToken.isValid()) {
            throw new BadRequestException(
                    "Refresh token has expired or been revoked"
            );
        }

        User user = refreshToken.getUser();

        if (!user.isActive()) {
            throw new BadRequestException("User account is disabled");
        }

        // Revoke the used token before issuing a new one.
        refreshToken.setRevoked(true);

        refreshTokenRepository.save(refreshToken);

        return buildAuthResponse(user);
    }

    /**
     * Log out a user and revoke all their refresh tokens.
     */
    @Transactional
    public void logout(String username, String clientIp) {

        User user = userRepository.findByUsername(username)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found")
                );

        refreshTokenRepository.revokeAllByUser(user);

        SecurityContextHolder.clearContext();

        auditService.log(
                "USER_LOGOUT",
                "User",
                user.getId(),
                "User logged out: " + username,
                clientIp,
                true
        );

        log.info("User logged out: {}", username);
    }

    /**
     * Change the authenticated user's password.
     */
    @Transactional
    public void changePassword(
            String username,
            ChangePasswordRequest request,
            String clientIp
    ) {

        User user = userRepository.findByUsername(username)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found")
                );

        if (!passwordEncoder.matches(
                request.getCurrentPassword(),
                user.getPasswordHash()
        )) {

            auditService.log(
                    "PASSWORD_CHANGE_FAILED",
                    "User",
                    user.getId(),
                    "Incorrect current password during password change",
                    clientIp,
                    false
            );

            throw new BadRequestException(
                    "Current password is incorrect"
            );
        }

        if (passwordEncoder.matches(
                request.getNewPassword(),
                user.getPasswordHash()
        )) {

            throw new BadRequestException(
                    "New password must be different from current password"
            );
        }

        // Update the managed entity.
        // JPA dirty checking automatically persists this change
        // when the transaction commits.
        user.setPasswordHash(
                passwordEncoder.encode(request.getNewPassword())
        );

        // Revoke all existing refresh tokens after password change.
        refreshTokenRepository.revokeAllByUser(user);

        auditService.log(
                "PASSWORD_CHANGED",
                "User",
                user.getId(),
                "Password changed for user: " + username,
                clientIp,
                true
        );

        log.info("Password changed successfully for user: {}", username);
    }

    /**
     * Build the authentication response with access and refresh tokens.
     */
    private AuthResponse buildAuthResponse(User user) {

        var roles = user.getRoles()
                .stream()
                .map(role -> role.getName().name())
                .collect(Collectors.toList());

        String accessToken = jwtTokenProvider.generateAccessToken(
                user.getUsername(),
                roles
        );

        String refreshTokenValue =
                jwtTokenProvider.generateRefreshTokenValue();

        saveRefreshToken(refreshTokenValue, user);

        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshTokenValue)
                .tokenType("Bearer")
                .expiresIn(jwtTokenProvider.getAccessTokenExpirationMs())
                .user(mapToUserResponse(user))
                .build();
    }

    /**
     * Persist only the SHA-256 hash of the refresh token.
     */
    private void saveRefreshToken(String rawToken, User user) {

        LocalDateTime expiresAt = LocalDateTime.now()
                .plusSeconds(
                        jwtTokenProvider.getRefreshTokenExpirationMs() / 1000
                );

        RefreshToken token = RefreshToken.builder()
                .tokenHash(hashToken(rawToken))
                .user(user)
                .expiresAt(expiresAt)
                .revoked(false)
                .build();

        refreshTokenRepository.save(token);
    }

    /**
     * Hash refresh tokens using SHA-256.
     */
    private String hashToken(String rawToken) {

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            byte[] hashBytes = digest.digest(
                    rawToken.getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(hashBytes);

        } catch (NoSuchAlgorithmException ex) {

            throw new RuntimeException(
                    "SHA-256 not available",
                    ex
            );
        }
    }

    /**
     * Convert User entity into a safe API response.
     */
    public UserResponse mapToUserResponse(User user) {

        return UserResponse.builder()
                .id(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .fullName(user.getFullName())
                .active(user.isActive())
                .roles(
                        user.getRoles()
                                .stream()
                                .map(role -> role.getName().name())
                                .collect(Collectors.toSet())
                )
                .createdAt(user.getCreatedAt())
                .build();
    }
}
