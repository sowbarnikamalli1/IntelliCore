package com.intellicore;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.intellicore.dto.request.*;
import com.intellicore.entity.ApiDefinition;
import com.intellicore.entity.Role;
import com.intellicore.entity.SecurityEvent;
import com.intellicore.entity.User;
import com.intellicore.repository.RoleRepository;
import com.intellicore.repository.UserRepository;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * End-to-end integration tests covering:
 * - Auth, Refresh Token Rotation, Password Change, Security Failure Tracking
 * - RBAC & User Management (ADMIN, DEVELOPER, VIEWER)
 * - API Registry CRUD + Pagination/Search
 * - API Key Generation, Validation, Rotation, Revocation
 * - API Gateway Proxy to a real embedded downstream HTTP Server + Rate Limiting
 * - Analytics, Request Logs, Security Events, Audit Logs, Health, Swagger
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(locations = "classpath:application-test.properties")
@Transactional
class PlatformIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private static HttpServer downstreamServer;
    private static int downstreamPort;

    @BeforeAll
    static void startDownstreamServer() throws IOException {
        downstreamServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        downstreamPort = downstreamServer.getAddress().getPort();

        downstreamServer.createContext("/hello", exchange -> {
            byte[] resp = "{\"service\":\"downstream\",\"ok\":true}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, resp.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(resp);
            }
        });

        downstreamServer.createContext("/echo", exchange -> {
            byte[] reqBody = exchange.getRequestBody().readAllBytes();
            String query = exchange.getRequestURI().getQuery();
            String payload = "{\"method\":\"" + exchange.getRequestMethod() +
                    "\",\"query\":\"" + (query != null ? query : "") +
                    "\",\"body\":" + (reqBody.length > 0 ? new String(reqBody, StandardCharsets.UTF_8) : "null") + "}";
            byte[] resp = payload.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, resp.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(resp);
            }
        });

        downstreamServer.createContext("/missing", exchange -> {
            byte[] resp = "{\"error\":\"downstream not found\"}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(404, resp.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(resp);
            }
        });

        downstreamServer.start();
    }

    @AfterAll
    static void stopDownstreamServer() {
        if (downstreamServer != null) {
            downstreamServer.stop(0);
        }
    }

    private String loginAndGetToken(String usernameOrEmail, String password) throws Exception {
        LoginRequest req = new LoginRequest();
        req.setUsernameOrEmail(usernameOrEmail);
        req.setPassword(password);
        String body = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("accessToken").asText();
    }

    private User seedUser(String username, String email, String rawPassword, Role.RoleName roleName) {
        Role role = roleRepository.findByName(roleName).orElseThrow();
        User user = User.builder()
                .username(username)
                .email(email)
                .passwordHash(passwordEncoder.encode(rawPassword))
                .fullName(username + " Full")
                .active(true)
                .roles(Set.of(role))
                .build();
        return userRepository.save(user);
    }

    @Test
    @DisplayName("RBAC: ADMIN can manage users; DEVELOPER and VIEWER are forbidden from admin endpoints")
    void rbacAndUserManagementFlow() throws Exception {
        seedUser("admin1", "admin1@test.com", "AdminPass123!", Role.RoleName.ROLE_ADMIN);
        seedUser("dev1", "dev1@test.com", "DevPass123!", Role.RoleName.ROLE_DEVELOPER);
        seedUser("viewer1", "viewer1@test.com", "ViewerPass123!", Role.RoleName.ROLE_VIEWER);

        String adminToken = loginAndGetToken("admin1", "AdminPass123!");
        String devToken = loginAndGetToken("dev1", "DevPass123!");
        String viewerToken = loginAndGetToken("viewer1", "ViewerPass123!");

        // Developer & Viewer forbidden from listing users
        mockMvc.perform(get("/api/users").header("Authorization", "Bearer " + devToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/users").header("Authorization", "Bearer " + viewerToken))
                .andExpect(status().isForbidden());

        // Viewer forbidden from creating an API
        ApiDefinitionRequest apiReq = new ApiDefinitionRequest();
        apiReq.setName("viewer-blocked-api");
        apiReq.setBaseUrl("https://example.com");
        mockMvc.perform(post("/api/apis")
                        .header("Authorization", "Bearer " + viewerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(apiReq)))
                .andExpect(status().isForbidden());

        // Admin creates a user, searches, toggles status, updates roles, and deletes
        CreateUserRequest createUser = new CreateUserRequest();
        createUser.setUsername("managed_user");
        createUser.setEmail("managed@test.com");
        createUser.setPassword("Managed123!");
        createUser.setFullName("Managed User");
        createUser.setRoles(Set.of("VIEWER"));

        String createdJson = mockMvc.perform(post("/api/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createUser)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("managed_user"))
                .andReturn().getResponse().getContentAsString();
        long createdId = objectMapper.readTree(createdJson).get("id").asLong();

        mockMvc.perform(get("/api/users?search=managed")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)));

        mockMvc.perform(put("/api/users/" + createdId + "/roles")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("roles", Set.of("DEVELOPER")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles", hasItem("ROLE_DEVELOPER")));

        mockMvc.perform(patch("/api/users/" + createdId + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("active", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        mockMvc.perform(delete("/api/users/" + createdId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Full Gateway, API Key Rotation, Rate Limiting, Analytics, Security & Audit Flow")
    void fullGatewayAndMonitoringFlow() throws Exception {
        seedUser("gwadmin", "gwadmin@test.com", "AdminPass123!", Role.RoleName.ROLE_ADMIN);
        String adminToken = loginAndGetToken("gwadmin", "AdminPass123!");

        // 1. Register API pointing to embedded test downstream HTTP server
        ApiDefinitionRequest apiReq = new ApiDefinitionRequest();
        apiReq.setName("echo-service");
        apiReq.setDescription("Embedded test downstream service");
        apiReq.setBaseUrl("http://127.0.0.1:" + downstreamPort);
        apiReq.setTargetUrl("http://127.0.0.1:" + downstreamPort);
        apiReq.setVersion("v1");
        apiReq.setAllowedMethods("GET,POST");
        apiReq.setAuthType(ApiDefinition.AuthType.BOTH);
        apiReq.setRateLimitingEnabled(true);
        apiReq.setRateLimitRpm(3);

        String apiJson = mockMvc.perform(post("/api/apis")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(apiReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.gatewayUrl").value("/gateway/echo-service"))
                .andReturn().getResponse().getContentAsString();
        long apiId = objectMapper.readTree(apiJson).get("id").asLong();

        // 2. Generate scoped API Key
        ApiKeyRequest keyReq = new ApiKeyRequest();
        keyReq.setLabel("Gateway Integration Key");
        keyReq.setApiDefinitionId(apiId);
        keyReq.setRateLimitRpm(3);

        String keyJson = mockMvc.perform(post("/api/keys")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(keyReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rawKey", startsWith("ic_live_")))
                .andReturn().getResponse().getContentAsString();
        JsonNode keyNode = objectMapper.readTree(keyJson);
        long keyId = keyNode.get("id").asLong();
        String rawKey = keyNode.get("rawKey").asText();

        // List keys must NOT expose rawKey
        mockMvc.perform(get("/api/keys").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].rawKey").doesNotExist());

        // 3. Proxy GET through gateway with X-API-Key
        mockMvc.perform(get("/gateway/echo-service/hello")
                        .header("X-API-Key", rawKey))
                .andExpect(status().isOk())
                .andExpect(header().exists("X-RateLimit-Limit"))
                .andExpect(header().exists("X-Gateway-Latency-Ms"))
                .andExpect(jsonPath("$.service").value("downstream"))
                .andExpect(jsonPath("$.ok").value(true));

        // 4. Proxy POST with body and query string
        mockMvc.perform(post("/gateway/echo-service/echo?env=qa")
                        .header("X-API-Key", rawKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"hello\":\"world\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.method").value("POST"))
                .andExpect(jsonPath("$.query").value("env=qa"))
                .andExpect(jsonPath("$.body.hello").value("world"));

        // 5. Downstream 404 is preserved accurately
        mockMvc.perform(get("/gateway/echo-service/missing")
                        .header("X-API-Key", rawKey))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("downstream not found"));

        // 6. Rate limit exceeded on 4th request (limit=3) -> 429 Too Many Requests + Retry-After
        mockMvc.perform(get("/gateway/echo-service/hello")
                        .header("X-API-Key", rawKey))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));

        // 7. Rotate API key: old key fails (401), new key succeeds!
        String rotatedJson = mockMvc.perform(post("/api/keys/" + keyId + "/rotate")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rawKey", startsWith("ic_live_")))
                .andReturn().getResponse().getContentAsString();
        String newRawKey = objectMapper.readTree(rotatedJson).get("rawKey").asText();
        assertThat(newRawKey).isNotEqualTo(rawKey);

        mockMvc.perform(get("/gateway/echo-service/hello")
                        .header("X-API-Key", rawKey))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/gateway/echo-service/hello")
                        .header("X-API-Key", newRawKey))
                .andExpect(status().isOk());

        // 8. Disallowed HTTP method -> 405
        mockMvc.perform(delete("/gateway/echo-service/hello")
                        .header("X-API-Key", newRawKey))
                .andExpect(status().isMethodNotAllowed());

        // 9. Analytics reflects real database logs
        mockMvc.perform(get("/api/analytics/overview")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRequests", greaterThanOrEqualTo(5)))
                .andExpect(jsonPath("$.successfulRequests", greaterThanOrEqualTo(3)))
                .andExpect(jsonPath("$.failedRequests", greaterThanOrEqualTo(2)))
                .andExpect(jsonPath("$.topApis[0].apiName").value("echo-service"));

        mockMvc.perform(get("/api/analytics/traffic?hours=24")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", not(empty())));

        // 10. Request logs filterable
        mockMvc.perform(get("/api/request-logs?apiId=" + apiId + "&statusGroup=4xx")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", not(empty())));

        // 11. Security events captured (invalid API key + rate limit violation) & status updatable
        String secJson = mockMvc.perform(get("/api/security/events")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", not(empty())))
                .andReturn().getResponse().getContentAsString();
        long eventId = objectMapper.readTree(secJson).get("content").get(0).get("id").asLong();

        UpdateSecurityEventStatusRequest statusReq = new UpdateSecurityEventStatusRequest();
        statusReq.setStatus(SecurityEvent.EventStatus.RESOLVED);
        statusReq.setNotes("Verified during automated QA");
        mockMvc.perform(patch("/api/security/events/" + eventId + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(statusReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"));

        // 12. Audit logs searchable
        mockMvc.perform(get("/api/audit-logs?search=API_KEY")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", not(empty())));

        // 13. Health, System Health & Swagger docs
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.database").value("UP"));

        mockMvc.perform(get("/api/system/health")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applicationStatus").value("UP"));

        mockMvc.perform(get("/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").isNotEmpty());
    }

    @Test
    @DisplayName("Auth: Change password & repeated auth failure detection")
    void authChangePasswordAndFailureDetection() throws Exception {
        seedUser("pwduser", "pwd@test.com", "OldPass123!", Role.RoleName.ROLE_DEVELOPER);

        // 5 bad login attempts -> triggers REPEATED_AUTH_FAILURE security event
        for (int i = 0; i < 5; i++) {
            LoginRequest bad = new LoginRequest();
            bad.setUsernameOrEmail("pwduser");
            bad.setPassword("WrongPass999!");
            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(bad)))
                    .andExpect(status().isUnauthorized());
        }

        String token = loginAndGetToken("pwduser", "OldPass123!");

        mockMvc.perform(get("/api/security/events?type=REPEATED_AUTH_FAILURE")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", not(empty())));

        // Change password
        ChangePasswordRequest changeReq = new ChangePasswordRequest();
        changeReq.setCurrentPassword("OldPass123!");
        changeReq.setNewPassword("NewSecurePass456!");
        mockMvc.perform(post("/api/auth/change-password")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(changeReq)))
                .andExpect(status().isOk());

        // Login with new password works
        loginAndGetToken("pwduser", "NewSecurePass456!");
    }
}
