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
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class JwtAccessDeniedHandler implements AccessDeniedHandler {

    private final ObjectMapper objectMapper;
    private final SecurityMonitoringService securityMonitoringService;

    @Override
    public void handle(HttpServletRequest request,
                       HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException {

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String username = auth != null ? auth.getName() : null;
        String path = request.getRequestURI();
        String clientIp = ClientIpUtils.getClientIp(request);

        log.warn("Forbidden access to {} by user={} from {}", path, username, clientIp);

        securityMonitoringService.recordEvent(
                SecurityEvent.EventType.UNAUTHORIZED_ACCESS,
                SecurityEvent.Severity.MEDIUM,
                clientIp,
                username,
                null,
                path,
                request.getMethod(),
                "Forbidden resource access attempt by '" + (username != null ? username : "anonymous") + "'",
                accessDeniedException.getMessage()
        );

        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", LocalDateTime.now().toString());
        body.put("status", HttpServletResponse.SC_FORBIDDEN);
        body.put("error", "Forbidden");
        body.put("message", "You do not have permission to perform this action.");
        body.put("path", path);

        objectMapper.writeValue(response.getOutputStream(), body);
    }
}
