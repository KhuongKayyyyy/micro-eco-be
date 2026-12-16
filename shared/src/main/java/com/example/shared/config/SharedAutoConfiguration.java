package com.example.shared.config;

import com.example.shared.filter.CorrelationIdFilter;
import com.example.shared.handler.GlobalExceptionHandler;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;

/**
 * Registers the shared foundation beans (correlation-ID filter and global
 * exception handler) for any service that depends on this library, without
 * requiring component scanning of the {@code com.example.shared} package.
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
}
