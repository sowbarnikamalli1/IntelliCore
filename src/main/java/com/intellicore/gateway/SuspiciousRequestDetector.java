package com.intellicore.gateway;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Detects suspicious request patterns in gateway traffic.
 *
 * Rules are transparent (documented here) and conservative —
 * false positives are logged but requests are not blocked by default.
 * Suspicious requests are flagged in the database for review.
 */
@Component
@Slf4j
public class SuspiciousRequestDetector {

    // ===== Suspicious path patterns =====
    // These patterns are associated with common attack probes.
    private static final List<String> SUSPICIOUS_PATTERNS = List.of(
            "../",          // Path traversal
            "..\\",         // Path traversal (Windows)
            "etc/passwd",   // Linux sensitive file probe
            "win.ini",      // Windows sensitive file probe
            "<script",      // XSS attempt
            "javascript:",  // XSS attempt
            "union select", // SQL injection
            "' or '1'='1",  // SQL injection
            "exec(",        // Code injection
            "/proc/",       // Linux proc filesystem probe
            "cmd.exe",      // Windows command probe
            "/etc/shadow",  // Linux shadow file probe
            "base64_decode" // PHP code injection probe
    );

    /**
     * Analyze a request path and return a detection result.
     */
    public DetectionResult analyze(String path, HttpServletRequest request) {
        String lowerPath = path.toLowerCase();
        String queryString = request.getQueryString();
        String combined = lowerPath + (queryString != null ? "?" + queryString.toLowerCase() : "");

        for (String pattern : SUSPICIOUS_PATTERNS) {
            if (combined.contains(pattern.toLowerCase())) {
                String reason = "Suspicious pattern detected: '" + pattern + "'";
                log.warn("Suspicious request detected — pattern: '{}', path: {}, ip: {}",
                        pattern, path, request.getRemoteAddr());
                return new DetectionResult(true, reason);
            }
        }

        return new DetectionResult(false, null);
    }

    /**
     * Result of a suspicious request analysis.
     */
    public record DetectionResult(boolean isSuspicious, String getReason) {}
}
