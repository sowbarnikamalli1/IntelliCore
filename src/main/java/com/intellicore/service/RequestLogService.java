package com.intellicore.service;

import com.intellicore.dto.response.ApiRequestLogResponse;
import com.intellicore.entity.ApiRequestLog;
import com.intellicore.exception.ResourceNotFoundException;
import com.intellicore.repository.ApiRequestLogRepository;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class RequestLogService {

    private final ApiRequestLogRepository requestLogRepository;

    @Transactional(readOnly = true)
    public Page<ApiRequestLogResponse> getRequestLogs(
            Long apiId,
            String method,
            Integer statusCode,
            String statusGroup,
            Boolean suspicious,
            LocalDateTime startDate,
            LocalDateTime endDate,
            String search,
            int page,
            int size) {

        Specification<ApiRequestLog> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (apiId != null) {
                predicates.add(cb.equal(root.get("apiDefinition").get("id"), apiId));
            }
            if (method != null && !method.isBlank()) {
                predicates.add(cb.equal(cb.upper(root.get("method")), method.trim().toUpperCase()));
            }
            if (statusCode != null) {
                predicates.add(cb.equal(root.get("statusCode"), statusCode));
            } else if (statusGroup != null && !statusGroup.isBlank()) {
                switch (statusGroup.toLowerCase()) {
                    case "2xx" -> predicates.add(cb.between(root.get("statusCode"), 200, 299));
                    case "3xx" -> predicates.add(cb.between(root.get("statusCode"), 300, 399));
                    case "4xx" -> predicates.add(cb.between(root.get("statusCode"), 400, 499));
                    case "5xx" -> predicates.add(cb.between(root.get("statusCode"), 500, 599));
                }
            }
            if (suspicious != null) {
                predicates.add(cb.equal(root.get("suspicious"), suspicious));
            }
            if (startDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), startDate));
            }
            if (endDate != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), endDate));
            }
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase() + "%";
                var apiJoin = root.join("apiDefinition", JoinType.LEFT);
                var userJoin = root.join("user", JoinType.LEFT);
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("path")), pattern),
                        cb.like(cb.lower(cb.coalesce(root.get("clientIp"), "")), pattern),
                        cb.like(cb.lower(cb.coalesce(apiJoin.get("name"), "")), pattern),
                        cb.like(cb.lower(cb.coalesce(userJoin.get("username"), "")), pattern)
                ));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return requestLogRepository.findAll(spec, pageable).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public ApiRequestLogResponse getById(Long id) {
        ApiRequestLog log = requestLogRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("ApiRequestLog", id));
        return toResponse(log);
    }

    public ApiRequestLogResponse toResponse(ApiRequestLog log) {
        return ApiRequestLogResponse.builder()
                .id(log.getId())
                .apiId(log.getApiDefinition() != null ? log.getApiDefinition().getId() : null)
                .apiName(log.getApiDefinition() != null ? log.getApiDefinition().getName() : null)
                .userId(log.getUser() != null ? log.getUser().getId() : null)
                .username(log.getUser() != null ? log.getUser().getUsername() : null)
                .apiKeyId(log.getApiKeyId())
                .authMethod(log.getAuthMethod())
                .method(log.getMethod())
                .path(log.getPath())
                .statusCode(log.getStatusCode())
                .durationMs(log.getDurationMs())
                .clientIp(log.getClientIp())
                .userAgent(log.getUserAgent())
                .suspicious(log.isSuspicious())
                .suspiciousReason(log.getSuspiciousReason())
                .createdAt(log.getCreatedAt())
                .build();
    }
}
