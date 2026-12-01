package com.intellicore.controller;

import com.intellicore.dto.request.ChangePasswordRequest;
import com.intellicore.dto.request.LoginRequest;
import com.intellicore.dto.request.RefreshTokenRequest;
import com.intellicore.dto.request.RegisterRequest;
import com.intellicore.dto.response.AuthResponse;
import com.intellicore.service.AuthService;
import com.intellicore.util.ClientIpUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Authentication endpoints — register, login, refresh, logout, password management.
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "User registration, login, token refresh, logout, and password management")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    @Operation(summary = "Register a new user account")
    public ResponseEntity<AuthResponse> register(
            @Valid @RequestBody RegisterRequest request,
            HttpServletRequest httpRequest) {
        AuthResponse response = authService.register(request, ClientIpUtils.getClientIp(httpRequest));
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/login")
    @Operation(summary = "Login and receive JWT access and refresh tokens")
    public ResponseEntity<AuthResponse> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest) {
        return ResponseEntity.ok(authService.login(request, ClientIpUtils.getClientIp(httpRequest)));
    }

    @PostMapping("/refresh")
    @Operation(summary = "Exchange a refresh token for new access and refresh tokens")
    public ResponseEntity<AuthResponse> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return ResponseEntity.ok(authService.refreshToken(request));
    }

    @PostMapping("/logout")
    @Operation(summary = "Logout and revoke active refresh tokens")
    public ResponseEntity<Map<String, String>> logout(
            @AuthenticationPrincipal UserDetails userDetails,
            HttpServletRequest httpRequest) {
        if (userDetails != null) {
            authService.logout(userDetails.getUsername(), ClientIpUtils.getClientIp(httpRequest));
        }
        return ResponseEntity.ok(Map.of("message", "Logged out successfully"));
    }

    @PostMapping("/change-password")
    @Operation(summary = "Change password for the currently authenticated user")
    public ResponseEntity<Map<String, String>> changePassword(
            @AuthenticationPrincipal UserDetails userDetails,
            @Valid @RequestBody ChangePasswordRequest request,
            HttpServletRequest httpRequest) {
        authService.changePassword(userDetails.getUsername(), request, ClientIpUtils.getClientIp(httpRequest));
        return ResponseEntity.ok(Map.of("message", "Password updated successfully. Please sign in again."));
    }

    @GetMapping("/forgot-password/status")
    @Operation(summary = "Check whether email-based self-service password reset is configured")
    public ResponseEntity<Map<String, Object>> forgotPasswordStatus() {
        return ResponseEntity.ok(Map.of(
                "configured", false,
                "message", "Self-service email password reset is not configured on this server (no SMTP provider enabled). Please contact an administrator to reset your password."
        ));
    }
}
