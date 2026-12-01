package com.intellicore.gateway;

import com.intellicore.entity.ApiDefinition;
import com.intellicore.entity.ApiKey;
import com.intellicore.entity.ApiRequestLog;
import com.intellicore.entity.SecurityEvent;
import com.intellicore.entity.User;
import com.intellicore.exception.*;
import com.intellicore.ratelimit.RateLimiterService;
import com.intellicore.repository.ApiDefinitionRepository;
import com.intellicore.repository.ApiRequestLogRepository;
import com.intellicore.repository.UserRepository;
import com.intellicore.service.ApiKeyService;
import com.intellicore.service.SecurityMonitoringService;
import com.intellicore.util.ClientIpUtils;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.core5.util.Timeout;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.client.DefaultResponseErrorHandler;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * API Gateway Service — authenticates, rate-limits, inspects, and proxies
 * incoming requests to registered downstream API services.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class GatewayService {

    private final ApiDefinitionRepository apiDefinitionRepository;
    private final ApiRequestLogRepository requestLogRepository;
    private final UserRepository userRepository;
    private final ApiKeyService apiKeyService;
    private final RateLimiterService rateLimiterService;
    private final SuspiciousRequestDetector suspiciousRequestDetector;
    private final SecurityMonitoringService securityMonitoringService;
    private final MeterRegistry meterRegistry;

    @Value("${app.gateway.timeout-ms:10000}")
    private int defaultTimeoutMs;

    @Value("${app.gateway.allow-localhost:false}")
    private boolean allowLocalhost;

    private static final Set<String> BLOCKED_REQUEST_HEADERS = Set.of(
            "authorization", "cookie", "x-api-key", "host",
            "x-forwarded-for", "x-real-ip", "content-length"
    );

    private static final Set<String> HOP_BY_HOP_RESPONSE_HEADERS = Set.of(
            "transfer-encoding", "connection", "keep-alive", "proxy-authenticate",
            "proxy-authorization", "te", "trailers", "upgrade"
    );

    private static final List<String> ALWAYS_BLOCKED_RANGES = List.of(
            "169.254.", "0.0.0.0"
    );

    private static final List<String> PRIVATE_IP_RANGES = List.of(
            "localhost", "127.", "10.", "172.16.", "172.17.", "172.18.",
            "172.19.", "172.20.", "172.21.", "172.22.", "172.23.", "172.24.",
            "172.25.", "172.26.", "172.27.", "172.28.", "172.29.", "172.30.", "172.31.",
            "192.168.", "::1", "[::1]"
    );

    public ResponseEntity<byte[]> route(String apiName, String path,
                                        HttpMethod method, byte[] body,
                                        HttpServletRequest request) {
        long startTime = System.currentTimeMillis();
        String clientIp = ClientIpUtils.getClientIp(request);
        String userAgent = request.getHeader("User-Agent");

        // 1. Lookup API definition
        ApiDefinition api = apiDefinitionRepository.findByName(apiName)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "API '" + apiName + "' not found in registry"));

        if (!api.isActive()) {
            logRequest(api, null, null, "NONE", method.name(), path, 400,
                    System.currentTimeMillis() - startTime, clientIp, userAgent, false, null);
            throw new BadRequestException("API '" + apiName + "' is currently disabled");
        }

        // 2. Validate HTTP method against API configuration
        validateAllowedMethod(api, method, path, clientIp, userAgent, startTime);

        // 3. Authenticate request according to API's authType (JWT / API_KEY / BOTH / NONE)
        GatewayPrincipal principal = authenticateGatewayRequest(api, method, path, clientIp, userAgent, startTime);

        // 4. Apply rate limiting (API Key RPM > API RPM > Global default)
        RateLimiterService.RateLimitDecision rateLimitDecision = null;
        if (api.isRateLimitingEnabled()) {
            int rpm = resolveEffectiveRpm(api, principal.apiKey());
            String rateKey = buildRateLimitKey(api.getName(), principal, clientIp);
            try {
                rateLimitDecision = rateLimiterService.checkRateLimit(rateKey, rpm);
            } catch (RateLimitExceededException ex) {
                securityMonitoringService.recordEvent(
                        SecurityEvent.EventType.RATE_LIMIT_VIOLATION,
                        SecurityEvent.Severity.MEDIUM,
                        clientIp,
                        principal.username(),
                        api.getName(),
                        path,
                        method.name(),
                        "Rate limit exceeded on API '" + api.getName() + "' (" + rpm + " rpm)",
                        "Rate key: " + rateKey
                );
                logRequest(api, principal.user(), principal.apiKeyId(), principal.authMethod(),
                        method.name(), path, 429, System.currentTimeMillis() - startTime,
                        clientIp, userAgent, false, null);
                throw ex;
            }
        }

        // 5. SSRF protection on upstream target URL
        String targetBase = api.resolveUpstreamUrl();
        validateUpstreamUrl(targetBase, api, principal, method, path, clientIp, userAgent, startTime);

        // 6. Suspicious request pattern inspection
        SuspiciousRequestDetector.DetectionResult detection =
                suspiciousRequestDetector.analyze(path, request);
        if (detection.isSuspicious()) {
            securityMonitoringService.recordEvent(
                    SecurityEvent.EventType.SUSPICIOUS_REQUEST,
                    SecurityEvent.Severity.MEDIUM,
                    clientIp,
                    principal.username(),
                    api.getName(),
                    path,
                    method.name(),
                    "Suspicious request detected on '" + api.getName() + "': " + detection.getReason(),
                    "Query=" + request.getQueryString()
            );
        }

        // 7. Build upstream URL & sanitized headers
        URI upstreamUri = buildUpstreamUri(targetBase, path, request.getQueryString());
        HttpHeaders forwardHeaders = buildSafeHeaders(request, principal);

        // 8. Execute downstream request with configured timeout and error pass-through
        int timeout = api.getTimeoutMs() != null && api.getTimeoutMs() > 0 ? api.getTimeoutMs() : defaultTimeoutMs;
        RestTemplate restTemplate = createGatewayRestTemplate(timeout);

        ResponseEntity<byte[]> upstreamResponse;
        try {
            HttpEntity<byte[]> entity = new HttpEntity<>(body, forwardHeaders);
            upstreamResponse = restTemplate.exchange(upstreamUri, method, entity, byte[].class);
        } catch (ResourceAccessException ex) {
            long duration = System.currentTimeMillis() - startTime;
            boolean isTimeout = ex.getCause() instanceof SocketTimeoutException
                    || (ex.getMessage() != null && ex.getMessage().toLowerCase().contains("timed out"));
            int status = isTimeout ? 504 : 502;
            log.error("Gateway upstream failure [{}] for API {} ({}): {}", status, apiName, upstreamUri, ex.getMessage());
            logRequest(api, principal.user(), principal.apiKeyId(), principal.authMethod(),
                    method.name(), path, status, duration, clientIp, userAgent,
                    detection.isSuspicious(), detection.getReason());
            recordMetrics(apiName, method.name(), status, duration);
            throw new GatewayException(
                    isTimeout ? HttpStatus.GATEWAY_TIMEOUT : HttpStatus.BAD_GATEWAY,
                    isTimeout
                            ? "Upstream service timed out after " + timeout + "ms"
                            : "Upstream service unavailable: " + ex.getMessage());
        } catch (Exception ex) {
            long duration = System.currentTimeMillis() - startTime;
            log.error("Gateway error for API {}: {}", apiName, ex.getMessage());
            logRequest(api, principal.user(), principal.apiKeyId(), principal.authMethod(),
                    method.name(), path, 502, duration, clientIp, userAgent,
                    detection.isSuspicious(), detection.getReason());
            recordMetrics(apiName, method.name(), 502, duration);
            throw new GatewayException(HttpStatus.BAD_GATEWAY, "Upstream service error: " + ex.getMessage());
        }

        long durationMs = System.currentTimeMillis() - startTime;
        int statusCode = upstreamResponse.getStatusCode().value();

        logRequest(api, principal.user(), principal.apiKeyId(), principal.authMethod(),
                method.name(), path, statusCode, durationMs, clientIp, userAgent,
                detection.isSuspicious(), detection.getReason());
        recordMetrics(apiName, method.name(), statusCode, durationMs);

        HttpHeaders responseHeaders = filterResponseHeaders(upstreamResponse.getHeaders());
        responseHeaders.set("X-Gateway-Latency-Ms", String.valueOf(durationMs));
        responseHeaders.set("X-Gateway-Auth-Method", principal.authMethod());
        if (rateLimitDecision != null) {
            responseHeaders.set("X-RateLimit-Limit", String.valueOf(rateLimitDecision.limit()));
            responseHeaders.set("X-RateLimit-Remaining", String.valueOf(rateLimitDecision.remaining()));
            responseHeaders.set("X-RateLimit-Reset", String.valueOf(rateLimitDecision.resetEpochSeconds()));
        }

        return ResponseEntity.status(upstreamResponse.getStatusCode())
                .headers(responseHeaders)
                .body(upstreamResponse.getBody());
    }

    private void validateAllowedMethod(ApiDefinition api, HttpMethod method, String path,
                                       String clientIp, String userAgent, long startTime) {
        String configured = api.getAllowedMethods();
        if (configured == null || configured.isBlank()) {
            return;
        }
        Set<String> allowed = new HashSet<>();
        for (String m : configured.split(",")) {
            if (!m.isBlank()) {
                allowed.add(m.trim().toUpperCase());
            }
        }
        if (!allowed.isEmpty() && !allowed.contains(method.name().toUpperCase())) {
            logRequest(api, null, null, "NONE", method.name(), path, 405,
                    System.currentTimeMillis() - startTime, clientIp, userAgent, false, null);
            throw new GatewayException(HttpStatus.METHOD_NOT_ALLOWED,
                    "HTTP method " + method.name() + " is not allowed for API '" + api.getName() + "'");
        }
    }

    private GatewayPrincipal authenticateGatewayRequest(ApiDefinition api, HttpMethod method, String path,
                                                        String clientIp, String userAgent, long startTime) {
        ApiDefinition.AuthType policy = api.getAuthType() != null ? api.getAuthType() : ApiDefinition.AuthType.BOTH;
        return authenticateWithHeaders(api, policy, method, path, clientIp, userAgent, startTime);
    }

    private GatewayPrincipal authenticateWithHeaders(ApiDefinition api, ApiDefinition.AuthType policy,
                                                     HttpMethod method, String path,
                                                     String clientIp, String userAgent, long startTime) {
        HttpServletRequest currentRequest = ((org.springframework.web.context.request.ServletRequestAttributes)
                org.springframework.web.context.request.RequestContextHolder.currentRequestAttributes()).getRequest();

        String rawApiKey = currentRequest.getHeader("X-API-Key");
        String authHeader = currentRequest.getHeader("Authorization");
        if ((rawApiKey == null || rawApiKey.isBlank()) && authHeader != null && authHeader.startsWith("ApiKey ")) {
            rawApiKey = authHeader.substring(7).trim();
        }

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        boolean hasJwtAuth = auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken);
        User jwtUser = hasJwtAuth ? userRepository.findByUsername(auth.getName()).orElse(null) : null;

        // If Bearer header was provided but JWT failed validation
        if (authHeader != null && authHeader.startsWith("Bearer ") && jwtUser == null) {
            securityMonitoringService.recordEvent(
                    SecurityEvent.EventType.UNAUTHORIZED_ACCESS,
                    SecurityEvent.Severity.MEDIUM,
                    clientIp, null, api.getName(), path, method.name(),
                    "Invalid or expired JWT token presented to gateway for '" + api.getName() + "'",
                    null
            );
            logRequest(api, null, null, "JWT", method.name(), path, 401,
                    System.currentTimeMillis() - startTime, clientIp, userAgent, false, null);
            throw new UnauthorizedException("Invalid or expired Bearer token");
        }

        // Validate API Key if supplied
        ApiKey validKey = null;
        if (rawApiKey != null && !rawApiKey.isBlank()) {
            Optional<ApiKey> resolved = apiKeyService.validateAndTouchKey(rawApiKey);
            if (resolved.isEmpty()) {
                securityMonitoringService.recordEvent(
                        SecurityEvent.EventType.INVALID_API_KEY,
                        SecurityEvent.Severity.MEDIUM,
                        clientIp, jwtUser != null ? jwtUser.getUsername() : null,
                        api.getName(), path, method.name(),
                        "Invalid, expired, or revoked API key used for '" + api.getName() + "'",
                        "Key prefix: " + rawApiKey.substring(0, Math.min(10, rawApiKey.length()))
                );
                logRequest(api, jwtUser, null, "API_KEY", method.name(), path, 401,
                        System.currentTimeMillis() - startTime, clientIp, userAgent, false, null);
                throw new UnauthorizedException("Invalid, expired, or revoked API key");
            }
            validKey = resolved.get();

            // Check API-level key scoping
            if (validKey.getApiDefinition() != null && !validKey.getApiDefinition().getId().equals(api.getId())) {
                securityMonitoringService.recordEvent(
                        SecurityEvent.EventType.UNAUTHORIZED_ACCESS,
                        SecurityEvent.Severity.HIGH,
                        clientIp, validKey.getOwner() != null ? validKey.getOwner().getUsername() : null,
                        api.getName(), path, method.name(),
                        "API key #" + validKey.getId() + " scoped to '" + validKey.getApiDefinition().getName() +
                                "' attempted to access '" + api.getName() + "'",
                        null
                );
                logRequest(api, validKey.getOwner(), validKey.getId(), "API_KEY", method.name(), path, 403,
                        System.currentTimeMillis() - startTime, clientIp, userAgent, false, null);
                throw new ForbiddenException("This API key is not authorized for API '" + api.getName() + "'");
            }
        }

        // Enforce API auth policy
        switch (policy) {
            case API_KEY -> {
                if (validKey == null) {
                    recordMissingAuth(api, method, path, clientIp, userAgent, startTime, "API key required");
                }
                return new GatewayPrincipal(validKey.getOwner(), validKey, validKey.getId(),
                        validKey.getOwner() != null ? validKey.getOwner().getUsername() : null, "API_KEY");
            }
            case JWT -> {
                if (jwtUser == null) {
                    recordMissingAuth(api, method, path, clientIp, userAgent, startTime, "JWT Bearer authentication required");
                }
                return new GatewayPrincipal(jwtUser, null, null, jwtUser.getUsername(), "JWT");
            }
            case BOTH -> {
                if (validKey != null) {
                    User effectiveUser = validKey.getOwner() != null ? validKey.getOwner() : jwtUser;
                    return new GatewayPrincipal(effectiveUser, validKey, validKey.getId(),
                            effectiveUser != null ? effectiveUser.getUsername() : null, "API_KEY");
                }
                if (jwtUser != null) {
                    return new GatewayPrincipal(jwtUser, null, null, jwtUser.getUsername(), "JWT");
                }
                recordMissingAuth(api, method, path, clientIp, userAgent, startTime,
                        "Authentication required (provide Bearer JWT or X-API-Key)");
            }
            case NONE -> {
                if (validKey != null) {
                    return new GatewayPrincipal(validKey.getOwner(), validKey, validKey.getId(),
                            validKey.getOwner() != null ? validKey.getOwner().getUsername() : null, "API_KEY");
                }
                if (jwtUser != null) {
                    return new GatewayPrincipal(jwtUser, null, null, jwtUser.getUsername(), "JWT");
                }
                return new GatewayPrincipal(null, null, null, null, "ANONYMOUS");
            }
        }
        return new GatewayPrincipal(null, null, null, null, "ANONYMOUS");
    }

    private void recordMissingAuth(ApiDefinition api, HttpMethod method, String path,
                                   String clientIp, String userAgent, long startTime, String message) {
        securityMonitoringService.recordEvent(
                SecurityEvent.EventType.UNAUTHORIZED_ACCESS,
                SecurityEvent.Severity.LOW,
                clientIp, null, api.getName(), path, method.name(),
                "Unauthenticated gateway call to '" + api.getName() + "': " + message,
                null
        );
        logRequest(api, null, null, "NONE", method.name(), path, 401,
                System.currentTimeMillis() - startTime, clientIp, userAgent, false, null);
        throw new UnauthorizedException(message);
    }

    private int resolveEffectiveRpm(ApiDefinition api, ApiKey apiKey) {
        if (apiKey != null && apiKey.getRateLimitRpm() != null && apiKey.getRateLimitRpm() > 0) {
            return apiKey.getRateLimitRpm();
        }
        return api.getRateLimitRpm() != null && api.getRateLimitRpm() > 0 ? api.getRateLimitRpm() : 60;
    }

    private String buildRateLimitKey(String apiName, GatewayPrincipal principal, String clientIp) {
        if (principal.apiKeyId() != null) {
            return apiName + ":key:" + principal.apiKeyId();
        }
        if (principal.username() != null) {
            return apiName + ":user:" + principal.username();
        }
        return apiName + ":ip:" + clientIp;
    }

    private void validateUpstreamUrl(String baseUrl, ApiDefinition api, GatewayPrincipal principal,
                                     HttpMethod method, String path, String clientIp, String userAgent, long startTime) {
        String lowerUrl = baseUrl.toLowerCase();
        if (!lowerUrl.startsWith("http://") && !lowerUrl.startsWith("https://")) {
            throw new BadRequestException("Upstream URL must use HTTP or HTTPS protocol");
        }
        for (String blocked : ALWAYS_BLOCKED_RANGES) {
            if (lowerUrl.contains(blocked)) {
                recordSsrf(api, principal, method, path, clientIp, userAgent, startTime, baseUrl);
            }
        }
        if (!allowLocalhost) {
            for (String blocked : PRIVATE_IP_RANGES) {
                if (lowerUrl.contains(blocked)) {
                    recordSsrf(api, principal, method, path, clientIp, userAgent, startTime, baseUrl);
                }
            }
        }
    }

    private void recordSsrf(ApiDefinition api, GatewayPrincipal principal, HttpMethod method,
                            String path, String clientIp, String userAgent, long startTime, String baseUrl) {
        log.warn("SSRF attempt blocked — upstream URL contains restricted address: {}", baseUrl);
        securityMonitoringService.recordEvent(
                SecurityEvent.EventType.SSRF_ATTEMPT,
                SecurityEvent.Severity.CRITICAL,
                clientIp, principal.username(), api.getName(), path, method.name(),
                "Blocked SSRF attempt targeting restricted address: " + baseUrl,
                null
        );
        logRequest(api, principal.user(), principal.apiKeyId(), principal.authMethod(),
                method.name(), path, 400, System.currentTimeMillis() - startTime,
                clientIp, userAgent, true, "SSRF attempt blocked");
        throw new BadRequestException("Gateway routing to internal addresses is not allowed for security reasons");
    }

    private URI buildUpstreamUri(String baseUrl, String path, String queryString) {
        String base = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        String cleanPath = (path == null || path.isEmpty() || "/".equals(path))
                ? ""
                : (path.startsWith("/") ? path : "/" + path);

        if (cleanPath.contains("..") || cleanPath.contains("//")) {
            throw new BadRequestException("Invalid path: contains forbidden sequences");
        }

        String url = base + cleanPath;
        if (queryString != null && !queryString.isBlank()) {
            url += "?" + queryString;
        }
        return URI.create(url);
    }

    private HttpHeaders buildSafeHeaders(HttpServletRequest request, GatewayPrincipal principal) {
        HttpHeaders headers = new HttpHeaders();
        Enumeration<String> headerNames = request.getHeaderNames();
        if (headerNames != null) {
            while (headerNames.hasMoreElements()) {
                String name = headerNames.nextElement();
                if (!BLOCKED_REQUEST_HEADERS.contains(name.toLowerCase())) {
                    headers.set(name, request.getHeader(name));
                }
            }
        }
        headers.set("X-Forwarded-By", "IntelliCore-Gateway");
        if (principal.username() != null) {
            headers.set("X-Authenticated-User", principal.username());
        }
        return headers;
    }

    private HttpHeaders filterResponseHeaders(HttpHeaders upstream) {
        HttpHeaders filtered = new HttpHeaders();
        upstream.forEach((name, values) -> {
            if (!HOP_BY_HOP_RESPONSE_HEADERS.contains(name.toLowerCase())) {
                filtered.put(name, values);
            }
        });
        return filtered;
    }

    private RestTemplate createGatewayRestTemplate(int timeoutMs) {
        RequestConfig config = RequestConfig.custom()
                .setConnectTimeout(Timeout.ofMilliseconds(timeoutMs))
                .setResponseTimeout(Timeout.ofMilliseconds(timeoutMs))
                .build();
        CloseableHttpClient httpClient = HttpClients.custom()
                .setDefaultRequestConfig(config)
                .disableRedirectHandling()
                .build();
        HttpComponentsClientHttpRequestFactory factory = new HttpComponentsClientHttpRequestFactory(httpClient);
        RestTemplate restTemplate = new RestTemplate(factory);
        restTemplate.setErrorHandler(new DefaultResponseErrorHandler() {
            @Override
            public boolean hasError(ClientHttpResponse response) throws IOException {
                return false; // Forward downstream 4xx/5xx responses faithfully
            }
        });
        return restTemplate;
    }

    private void recordMetrics(String apiName, String method, int statusCode, long durationMs) {
        try {
            meterRegistry.counter("intellicore.gateway.requests.total",
                    "api", apiName,
                    "method", method,
                    "status", String.valueOf(statusCode)).increment();
            meterRegistry.timer("intellicore.gateway.requests.duration",
                    "api", apiName,
                    "method", method).record(durationMs, TimeUnit.MILLISECONDS);
        } catch (Exception ignored) {
        }
    }

    private void logRequest(ApiDefinition api, User user, Long apiKeyId, String authMethod,
                            String method, String path, int statusCode, long durationMs,
                            String clientIp, String userAgent, boolean suspicious, String suspiciousReason) {
        try {
            ApiRequestLog logEntry = ApiRequestLog.builder()
                    .apiDefinition(api)
                    .user(user)
                    .apiKeyId(apiKeyId)
                    .authMethod(authMethod)
                    .method(method)
                    .path(path != null && path.length() > 2000 ? path.substring(0, 2000) : (path != null ? path : "/"))
                    .statusCode(statusCode)
                    .durationMs(durationMs)
                    .clientIp(clientIp)
                    .userAgent(userAgent != null && userAgent.length() > 300 ? userAgent.substring(0, 300) : userAgent)
                    .suspicious(suspicious)
                    .suspiciousReason(suspiciousReason)
                    .build();

            requestLogRepository.save(logEntry);
        } catch (Exception e) {
            log.error("Failed to log API request: {}", e.getMessage());
        }
    }

    private record GatewayPrincipal(
            User user,
            ApiKey apiKey,
            Long apiKeyId,
            String username,
            String authMethod
    ) {}
}
