package com.intellicore.controller;

import com.intellicore.dto.request.ApiKeyRequest;
import com.intellicore.dto.response.ApiKeyResponse;
import com.intellicore.service.ApiKeyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * API Key management endpoints (generate, list, rotate, revoke).
 */
@RestController
@RequestMapping("/api/keys")
@RequiredArgsConstructor
@Tag(name = "API Keys", description = "Generate, rotate, and revoke API keys")
public class ApiKeyController {

    private final ApiKeyService apiKeyService;

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'DEVELOPER')")
    @Operation(summary = "Generate a new API key (raw key shown ONCE)")
    public ResponseEntity<ApiKeyResponse> createKey(@Valid @RequestBody ApiKeyRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(apiKeyService.createKey(request));
    }

    @GetMapping
    @Operation(summary = "List API keys (own keys, or all keys when admin passes all=true)")
    public ResponseEntity<List<ApiKeyResponse>> listKeys(
            @RequestParam(defaultValue = "false") boolean all) {
        return ResponseEntity.ok(apiKeyService.getKeys(all));
    }

    @PostMapping("/{id}/rotate")
    @PreAuthorize("hasAnyRole('ADMIN', 'DEVELOPER')")
    @Operation(summary = "Rotate an active API key (revokes old key and returns new raw key ONCE)")
    public ResponseEntity<ApiKeyResponse> rotateKey(@PathVariable Long id) {
        return ResponseEntity.ok(apiKeyService.rotateKey(id));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'DEVELOPER')")
    @Operation(summary = "Revoke an API key")
    public ResponseEntity<Map<String, String>> revokeKey(@PathVariable Long id) {
        apiKeyService.revokeKey(id);
        return ResponseEntity.ok(Map.of("message", "API key revoked successfully"));
    }
}
