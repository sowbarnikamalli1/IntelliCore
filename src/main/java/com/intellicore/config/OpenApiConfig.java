package com.intellicore.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * OpenAPI / Swagger configuration.
 * Configures JWT Bearer and X-API-Key authentication schemes in Swagger UI.
 * Access docs at: http://localhost:8081/swagger-ui.html
 */
@Configuration
public class OpenApiConfig {

    @Value("${server.port:8081}")
    private String serverPort;

    @Bean
    public OpenAPI openAPI() {
        final String bearerScheme = "BearerAuth";
        final String apiKeyScheme = "ApiKeyAuth";

        return new OpenAPI()
                .info(new Info()
                        .title("IntelliCore Enterprise API")
                        .version("1.0.0")
                        .description("Enterprise API Management, Gateway Proxy, Rate Limiting, and Security Monitoring Platform")
                        .contact(new Contact()
                                .name("IntelliCore Team")
                                .email("admin@intellicore.com")))
                .servers(List.of(new Server()
                        .url("http://localhost:" + serverPort)
                        .description("Local Development Server")))
                .addSecurityItem(new SecurityRequirement()
                        .addList(bearerScheme))
                .components(new Components()
                        .addSecuritySchemes(bearerScheme,
                                new SecurityScheme()
                                        .name(bearerScheme)
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")
                                        .description("Enter your JWT access token"))
                        .addSecuritySchemes(apiKeyScheme,
                                new SecurityScheme()
                                        .name("X-API-Key")
                                        .type(SecurityScheme.Type.APIKEY)
                                        .in(SecurityScheme.In.HEADER)
                                        .description("Enter an IntelliCore API key (for /gateway/** routes)")));
    }
}
