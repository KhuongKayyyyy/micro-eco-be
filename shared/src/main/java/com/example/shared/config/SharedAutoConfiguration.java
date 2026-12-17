package com.example.shared.config;

import com.example.shared.filter.CorrelationIdFilter;
import com.example.shared.handler.GlobalExceptionHandler;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Registers the shared foundation beans (correlation-ID filter, global
 * exception handler and OpenAPI/Swagger metadata) for any service that depends
 * on this library, without requiring component scanning of the
 * {@code com.example.shared} package.
 *
 * Swagger UI: http://localhost:&lt;port&gt;/swagger-ui.html
 * OpenAPI   : http://localhost:&lt;port&gt;/v3/api-docs
 */
@AutoConfiguration
@ConditionalOnWebApplication
public class SharedAutoConfiguration {

    @Bean
    public CorrelationIdFilter correlationIdFilter() {
        return new CorrelationIdFilter();
    }

    @Bean
    public GlobalExceptionHandler globalExceptionHandler() {
        return new GlobalExceptionHandler();
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(OpenAPI.class)
    static class OpenApiConfig {

        @Bean
        @ConditionalOnMissingBean
        public OpenAPI microEcoOpenAPI(@Value("${spring.application.name:service}") String appName,
                                       @Value("${server.port:8080}") int port,
                                       @Value("${openapi.servers:http://localhost:8000}") List<String> extraServers) {
            // Gateway first so "Try it out" goes through JWT validation; the own port is kept for direct calls.
            List<String> urls = new java.util.ArrayList<>(extraServers);
            urls.add("http://localhost:" + port);
            OpenAPI api = new OpenAPI()
                    .info(new Info()
                            .title("micro-eco " + appName + " API")
                            .version("v1")
                            .description("Public (/api/v1), admin (/api/v1/admin) and internal (/internal/v1) endpoints of "
                                    + appName + ". Through the gateway send header Authorization: Bearer <JWT>; "
                                    + "the gateway sets X-User-Id and X-User-Role."))
                    .components(new Components().addSecuritySchemes("bearerAuth", new SecurityScheme()
                            .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")));
            urls.stream().distinct().filter(u -> !u.isBlank()).forEach(u -> api.addServersItem(new Server().url(u.trim())));
            return api;
        }
    }
}

