package com.intellicore.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.intellicore.entity.SecurityEvent;
import com.intellicore.service.SecurityMonitoringService;
import com.intellicore.util.ClientIpUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Returns a standardized JSON 401 response when a request hits a protected endpoint
 * without valid authentication credentials.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class JwtAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ObjectMapper objectMapper;
    private final SecurityMonitoringService securityMonitoringService;

    @Override
    public void commence(HttpServletRequest request,
                         HttpServletResponse response,
                         AuthenticationException authException) throws IOException {

        String path = request.getRequestURI();
        String clientIp = ClientIpUtils.getClientIp(request);
        log.debug("Unauthorized request to {} from {}: {}", path, clientIp, authException.getMessage());

        securityMonitoringService.recordEvent(
                SecurityEvent.EventType.UNAUTHORIZED_ACCESS,
                SecurityEvent.Severity.LOW,
                clientIp,
                null,
                null,
                path,
                request.getMethod(),
                "Unauthenticated access attempt to protected resource: " + path,
                authException.getMessage()
        );

        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", LocalDateTime.now().toString());
        body.put("status", HttpServletResponse.SC_UNAUTHORIZED);
        body.put("error", "Unauthorized");
        body.put("message", "Authentication required. Please provide a valid Bearer token.");
        body.put("path", path);

        objectMapper.writeValue(response.getOutputStream(), body);
    }
}
