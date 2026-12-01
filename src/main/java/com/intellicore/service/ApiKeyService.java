package com.intellicore.service;

import com.intellicore.dto.request.ApiKeyRequest;
import com.intellicore.dto.response.ApiKeyResponse;
import com.intellicore.entity.ApiDefinition;
import com.intellicore.entity.ApiKey;
import com.intellicore.entity.User;
import com.intellicore.exception.BadRequestException;
import com.intellicore.exception.ForbiddenException;
import com.intellicore.exception.ResourceNotFoundException;
import com.intellicore.repository.ApiDefinitionRepository;
import com.intellicore.repository.ApiKeyRepository;
import com.intellicore.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Service for managing API keys.
 *
 * Security model:
 * - Raw key is generated using SecureRandom and shown ONCE at creation or rotation.
 * - Only a SHA-256 hash of the key is stored in the database.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ApiKeyService {

    private final ApiKeyRepository apiKeyRepository;
    private final ApiDefinitionRepository apiDefinitionRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    @Transactional
    public ApiKeyResponse createKey(ApiKeyRequest request) {
        User owner = getCurrentUser();

        String rawKey = generateSecureKey();
        String keyHash = hashKey(rawKey);
        String keyPrefix = rawKey.substring(0, Math.min(12, rawKey.length()));

        ApiDefinition apiDefinition = null;
        if (request.getApiDefinitionId() != null) {
            apiDefinition = apiDefinitionRepository.findById(request.getApiDefinitionId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "ApiDefinition", request.getApiDefinitionId()));
        }

        ApiKey apiKey = ApiKey.builder()
                .label(request.getLabel().trim())
                .keyHash(keyHash)
                .keyPrefix(keyPrefix)
                .owner(owner)
                .apiDefinition(apiDefinition)
                .rateLimitRpm(request.getRateLimitRpm())
                .active(true)
                .expiresAt(request.getExpiresAt())
                .build();

        ApiKey saved = apiKeyRepository.save(apiKey);

        auditService.log("API_KEY_CREATED", "ApiKey", saved.getId(),
                "API key created: " + saved.getLabel() +
                        (apiDefinition != null ? " (scoped to " + apiDefinition.getName() + ")" : " (all APIs)"),
                null, true);

        log.info("API key created for user: {}, label: {}", owner.getUsername(), saved.getLabel());
        return toResponse(saved, rawKey);
    }

    @Transactional(readOnly = true)
    public List<ApiKeyResponse> getKeys(boolean all) {
        User currentUser = getCurrentUser();
        boolean isAdmin = isAdmin(currentUser);
        List<ApiKey> keys = (all && isAdmin)
                ? apiKeyRepository.findAllByOrderByCreatedAtDesc()
                : apiKeyRepository.findByOwnerOrderByCreatedAtDesc(currentUser);

        return keys.stream()
                .map(k -> toResponse(k, null))
                .collect(Collectors.toList());
    }

    @Transactional
    public ApiKeyResponse rotateKey(Long id) {
        User actor = getCurrentUser();
        ApiKey existing = apiKeyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("ApiKey", id));

        assertCanManage(actor, existing);

        if (!existing.isActive()) {
            throw new BadRequestException("Cannot rotate a revoked API key. Generate a new key instead.");
        }

        // Revoke previous key
        existing.setActive(false);
        apiKeyRepository.save(existing);

        // Issue replacement key with same label, scope, and rate limit
        String rawKey = generateSecureKey();
        String keyHash = hashKey(rawKey);
        String keyPrefix = rawKey.substring(0, Math.min(12, rawKey.length()));

        LocalDateTime newExpiry = existing.getExpiresAt() != null && existing.getExpiresAt().isAfter(LocalDateTime.now())
                ? existing.getExpiresAt()
                : null;

        ApiKey rotated = ApiKey.builder()
                .label(existing.getLabel())
                .keyHash(keyHash)
                .keyPrefix(keyPrefix)
                .owner(existing.getOwner())
                .apiDefinition(existing.getApiDefinition())
                .rateLimitRpm(existing.getRateLimitRpm())
                .active(true)
                .expiresAt(newExpiry)
                .build();

        ApiKey saved = apiKeyRepository.save(rotated);

        auditService.log("API_KEY_ROTATED", "ApiKey", saved.getId(),
                "API key rotated from #" + existing.getId() + " to #" + saved.getId() + " (" + saved.getLabel() + ")",
                null, true);

        return toResponse(saved, rawKey);
    }

    @Transactional
    public void revokeKey(Long id) {
        User actor = getCurrentUser();
        ApiKey apiKey = apiKeyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("ApiKey", id));

        assertCanManage(actor, apiKey);

        apiKey.setActive(false);
        apiKeyRepository.save(apiKey);

        auditService.log("API_KEY_REVOKED", "ApiKey", id,
                "API key revoked: " + apiKey.getLabel(), null, true);

        log.info("API key revoked: id={}, label={}", id, apiKey.getLabel());
    }

    @Transactional
    public boolean validateKey(String rawKey) {
        return validateAndTouchKey(rawKey).isPresent();
    }

    @Transactional
    public Optional<ApiKey> validateAndTouchKey(String rawKey) {
        if (rawKey == null || rawKey.isBlank()) {
            return Optional.empty();
        }
        String keyHash = hashKey(rawKey.trim());
        Optional<ApiKey> found = apiKeyRepository.findByKeyHash(keyHash);
        if (found.isEmpty()) {
            return Optional.empty();
        }
        ApiKey key = found.get();
        if (!key.isValid() || (key.getOwner() != null && !key.getOwner().isActive())) {
            return Optional.empty();
        }
        key.setLastUsedAt(LocalDateTime.now());
        apiKeyRepository.save(key);
        return Optional.of(key);
    }

    private void assertCanManage(User actor, ApiKey key) {
        boolean isOwner = key.getOwner().getId().equals(actor.getId());
        if (!isOwner && !isAdmin(actor)) {
            throw new ForbiddenException("You can only manage your own API keys");
        }
    }

    private boolean isAdmin(User user) {
        return user.getRoles().stream()
                .anyMatch(r -> r.getName().name().equals("ROLE_ADMIN"));
    }

    private String generateSecureKey() {
        SecureRandom random = new SecureRandom();
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return "ic_live_" + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public String hashKey(String rawKey) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(rawKey.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 not available", e);
        }
    }

    private User getCurrentUser() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));
    }

    public ApiKeyResponse toResponse(ApiKey key, String rawKeyOnce) {
        boolean expired = key.getExpiresAt() != null && LocalDateTime.now().isAfter(key.getExpiresAt());
        return ApiKeyResponse.builder()
                .id(key.getId())
                .label(key.getLabel())
                .keyPrefix(key.getKeyPrefix())
                .rawKey(rawKeyOnce)
                .active(key.isActive())
                .expired(expired)
                .ownerUsername(key.getOwner() != null ? key.getOwner().getUsername() : null)
                .apiDefinitionId(key.getApiDefinition() != null ? key.getApiDefinition().getId() : null)
                .apiDefinitionName(key.getApiDefinition() != null ? key.getApiDefinition().getName() : null)
                .rateLimitRpm(key.getRateLimitRpm())
                .expiresAt(key.getExpiresAt())
                .lastUsedAt(key.getLastUsedAt())
                .createdAt(key.getCreatedAt())
                .build();
    }
}
