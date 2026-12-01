package com.intellicore.controller;

import com.intellicore.gateway.GatewayService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Centralized API Gateway proxy controller.
 * Proxies /gateway/{apiName}/** requests to the registered downstream service.
 */
@RestController
@RequestMapping("/gateway")
@RequiredArgsConstructor
@Tag(name = "Gateway", description = "Centralized API Gateway proxy with auth, rate limiting, and monitoring")
public class GatewayController {

    private final GatewayService gatewayService;

    @RequestMapping(
            value = {"/{apiName}", "/{apiName}/**"},
            method = {RequestMethod.GET, RequestMethod.POST, RequestMethod.PUT, RequestMethod.DELETE, RequestMethod.PATCH, RequestMethod.HEAD}
    )
    @Operation(summary = "Route an HTTP request through the API Gateway")
    public ResponseEntity<byte[]> proxy(
            @PathVariable String apiName,
            @RequestBody(required = false) byte[] body,
            HttpServletRequest request) {
        String path = extractPath(request, apiName);
        HttpMethod method = HttpMethod.valueOf(request.getMethod().toUpperCase());
        return gatewayService.route(apiName, path, method, body, request);
    }

    private String extractPath(HttpServletRequest request, String apiName) {
        String fullPath = request.getRequestURI();
        String prefix = "/gateway/" + apiName;
        if (fullPath.startsWith(prefix)) {
            String remainder = fullPath.substring(prefix.length());
            return remainder.isEmpty() ? "/" : remainder;
        }
        return "/";
    }
}
