package com.intellicore.service;

import com.intellicore.dto.request.ApiDefinitionRequest;
import com.intellicore.dto.response.ApiDefinitionResponse;
import com.intellicore.entity.ApiDefinition;
import com.intellicore.entity.User;
import com.intellicore.exception.BadRequestException;
import com.intellicore.exception.ConflictException;
import com.intellicore.exception.ResourceNotFoundException;
import com.intellicore.repository.ApiDefinitionRepository;
import com.intellicore.repository.ApiKeyRepository;
import com.intellicore.repository.ApiRequestLogRepository;
import com.intellicore.repository.UserRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Service for managing API definitions (CRUD, versioning, filtering, gateway configuration).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ApiDefinitionService {

    private final ApiDefinitionRepository apiDefinitionRepository;
    private final ApiKeyRepository apiKeyRepository;
    private final ApiRequestLogRepository apiRequestLogRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    @Transactional
    public ApiDefinitionResponse create(ApiDefinitionRequest request) {
        if (apiDefinitionRepository.existsByName(request.getName())) {
            throw new ConflictException("An API with name '" + request.getName() + "' already exists");
        }

        validateUrls(request.getBaseUrl(), request.getTargetUrl());
        User currentUser = getCurrentUser();

        String resolvedTarget = (request.getTargetUrl() != null && !request.getTargetUrl().isBlank())
                ? request.getTargetUrl().trim()
                : request.getBaseUrl().trim();

        ApiDefinition api = ApiDefinition.builder()
                .name(request.getName().trim())
                .description(request.getDescription())
                .baseUrl(request.getBaseUrl().trim())
                .targetUrl(resolvedTarget)
                .version(request.getVersion() != null && !request.getVersion().isBlank() ? request.getVersion().trim() : "v1")
                .allowedMethods(normalizeMethods(request.getAllowedMethods()))
                .authType(request.getAuthType() != null ? request.getAuthType() : ApiDefinition.AuthType.BOTH)
                .endpointConfig(request.getEndpointConfig())
                .timeoutMs(request.getTimeoutMs() != null ? request.getTimeoutMs() : 10000)
                .active(request.isActive())
                .rateLimitingEnabled(request.isRateLimitingEnabled())
                .rateLimitRpm(request.getRateLimitRpm() != null ? request.getRateLimitRpm() : 60)
                .createdBy(currentUser)
                .build();

        ApiDefinition saved = apiDefinitionRepository.save(api);

        auditService.log("API_CREATED", "ApiDefinition", saved.getId(),
                "API created: " + saved.getName() + " (" + saved.getVersion() + ")", null, true);

        log.info("API definition created: {} by {}", saved.getName(), currentUser.getUsername());
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public Page<ApiDefinitionResponse> findFiltered(String search, Boolean active, String version, String method, int page, int size) {
        Specification<ApiDefinition> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("name")), pattern),
                        cb.like(cb.lower(cb.coalesce(root.get("description"), "")), pattern),
                        cb.like(cb.lower(root.get("baseUrl")), pattern),
                        cb.like(cb.lower(cb.coalesce(root.get("targetUrl"), "")), pattern)
                ));
            }
            if (active != null) {
                predicates.add(cb.equal(root.get("active"), active));
            }
            if (version != null && !version.isBlank()) {
                predicates.add(cb.equal(cb.lower(root.get("version")), version.trim().toLowerCase()));
            }
            if (method != null && !method.isBlank()) {
                predicates.add(cb.like(cb.upper(cb.coalesce(root.get("allowedMethods"), "")), "%" + method.trim().toUpperCase() + "%"));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return apiDefinitionRepository.findAll(spec, pageable).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public List<ApiDefinitionResponse> findAll() {
        return apiDefinitionRepository.findAll().stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public ApiDefinitionResponse findById(Long id) {
        return toResponse(getApiOrThrow(id));
    }

    @Transactional
    public ApiDefinitionResponse update(Long id, ApiDefinitionRequest request) {
        ApiDefinition api = getApiOrThrow(id);

        if (!api.getName().equals(request.getName()) &&
                apiDefinitionRepository.existsByName(request.getName())) {
            throw new ConflictException("An API with name '" + request.getName() + "' already exists");
        }

        validateUrls(request.getBaseUrl(), request.getTargetUrl());

        String resolvedTarget = (request.getTargetUrl() != null && !request.getTargetUrl().isBlank())
                ? request.getTargetUrl().trim()
                : request.getBaseUrl().trim();

        api.setName(request.getName().trim());
        api.setDescription(request.getDescription());
        api.setBaseUrl(request.getBaseUrl().trim());
        api.setTargetUrl(resolvedTarget);
        api.setVersion(request.getVersion() != null && !request.getVersion().isBlank() ? request.getVersion().trim() : api.getVersion());
        api.setAllowedMethods(normalizeMethods(request.getAllowedMethods()));
        api.setAuthType(request.getAuthType() != null ? request.getAuthType() : api.getAuthType());
        api.setEndpointConfig(request.getEndpointConfig());
        if (request.getTimeoutMs() != null) {
            api.setTimeoutMs(request.getTimeoutMs());
        }
        api.setActive(request.isActive());
        api.setRateLimitingEnabled(request.isRateLimitingEnabled());
        if (request.getRateLimitRpm() != null) {
            api.setRateLimitRpm(request.getRateLimitRpm());
        }

        ApiDefinition saved = apiDefinitionRepository.save(api);

        auditService.log("API_UPDATED", "ApiDefinition", saved.getId(),
                "API updated: " + saved.getName(), null, true);

        return toResponse(saved);
    }

    @Transactional
    public void delete(Long id) {
        ApiDefinition api = getApiOrThrow(id);

        // Detach dependent API keys and request logs safely before removing the API definition
        apiKeyRepository.findAll().stream()
                .filter(k -> k.getApiDefinition() != null && k.getApiDefinition().getId().equals(id))
                .forEach(k -> {
                    k.setApiDefinition(null);
                    apiKeyRepository.save(k);
                });

        apiRequestLogRepository.findAll().stream()
                .filter(l -> l.getApiDefinition() != null && l.getApiDefinition().getId().equals(id))
                .forEach(l -> {
                    l.setApiDefinition(null);
                    apiRequestLogRepository.save(l);
                });

        String apiName = api.getName();
        apiDefinitionRepository.delete(api);

        auditService.log("API_DELETED", "ApiDefinition", id,
                "API deleted: " + apiName, null, true);

        log.info("API definition deleted: {}", apiName);
    }

    private void validateUrls(String baseUrl, String targetUrl) {
        if (!isValidHttpUrl(baseUrl)) {
            throw new BadRequestException("Base URL must start with http:// or https://");
        }
        if (targetUrl != null && !targetUrl.isBlank() && !isValidHttpUrl(targetUrl)) {
            throw new BadRequestException("Target URL must start with http:// or https://");
        }
    }

    private boolean isValidHttpUrl(String url) {
        String lower = url.trim().toLowerCase();
        return lower.startsWith("http://") || lower.startsWith("https://");
    }

    private String normalizeMethods(String methods) {
        if (methods == null || methods.isBlank()) {
            return "GET,POST,PUT,DELETE,PATCH";
        }
        return Arrays.stream(methods.split(","))
                .map(String::trim)
                .map(String::toUpperCase)
                .filter(m -> !m.isEmpty())
                .distinct()
                .collect(Collectors.joining(","));
    }

    private ApiDefinition getApiOrThrow(Long id) {
        return apiDefinitionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("ApiDefinition", id));
    }

    private User getCurrentUser() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));
    }

    public ApiDefinitionResponse toResponse(ApiDefinition api) {
        return ApiDefinitionResponse.builder()
                .id(api.getId())
                .name(api.getName())
                .description(api.getDescription())
                .baseUrl(api.getBaseUrl())
                .targetUrl(api.resolveUpstreamUrl())
                .gatewayUrl("/gateway/" + api.getName())
                .version(api.getVersion())
                .allowedMethods(api.getAllowedMethods() != null ? api.getAllowedMethods() : "GET,POST,PUT,DELETE,PATCH")
                .authType(api.getAuthType() != null ? api.getAuthType() : ApiDefinition.AuthType.BOTH)
                .endpointConfig(api.getEndpointConfig())
                .timeoutMs(api.getTimeoutMs() != null ? api.getTimeoutMs() : 10000)
                .active(api.isActive())
                .rateLimitingEnabled(api.isRateLimitingEnabled())
                .rateLimitRpm(api.getRateLimitRpm())
                .createdByUsername(api.getCreatedBy() != null ? api.getCreatedBy().getUsername() : null)
                .createdAt(api.getCreatedAt())
                .updatedAt(api.getUpdatedAt())
                .build();
    }
}
