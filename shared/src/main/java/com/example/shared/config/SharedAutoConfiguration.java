package com.example.shared.config;

import com.example.shared.filter.CorrelationIdFilter;
import com.example.shared.handler.GlobalExceptionHandler;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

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
        public OpenAPI microEcoOpenAPI(@Value("${spring.application.name:service}") String appName) {
            return new OpenAPI().info(new Info()
                    .title("micro-eco " + appName + " API")
                    .version("v1")
                    .description("Public (/api/v1), admin (/api/v1/admin) and internal (/internal/v1) endpoints of "
                            + appName + ". Pass header X-User-Id for user-scoped endpoints."));
        }
    }
}
