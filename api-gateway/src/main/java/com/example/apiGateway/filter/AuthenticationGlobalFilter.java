package com.example.apiGateway.filter;

import com.example.apiGateway.security.AccessPolicy;
import com.example.apiGateway.security.AccessPolicy.Access;
import com.example.apiGateway.security.JwtVerifier;
import com.example.apiGateway.security.JwtVerifier.AuthenticatedUser;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Optional;

/**
 * Edge authentication: blocks {@code /internal/**}, validates the bearer token, enforces roles and replaces any
 * client-sent {@code X-User-Id} / {@code X-User-Role} with values taken from the token.
 */
@Component
public class AuthenticationGlobalFilter implements GlobalFilter, Ordered {

    public static final String USER_ID_HEADER = "X-User-Id";
    public static final String USER_ROLE_HEADER = "X-User-Role";
    private static final String BEARER = "Bearer ";

    private final JwtVerifier jwtVerifier;

    public AuthenticationGlobalFilter(JwtVerifier jwtVerifier) {
        this.jwtVerifier = jwtVerifier;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getPath().value();
        String rawPath = request.getURI().getRawPath();

        if (AccessPolicy.isInternal(path)) {
            return reject(exchange, HttpStatus.NOT_FOUND, "NOT_FOUND", "Not found");
        }
        if (AccessPolicy.isSuspicious(rawPath)) {
            return reject(exchange, HttpStatus.BAD_REQUEST, "BAD_REQUEST", "Invalid request path");
        }

        Access required = AccessPolicy.resolve(request.getMethod().name(), path);
        Optional<AuthenticatedUser> user = authenticate(request);

        if (required != Access.PUBLIC) {
            if (user.isEmpty()) {
                return reject(exchange, HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Missing or invalid access token");
            }
            if (!AccessPolicy.permits(required, user.get().role())) {
                return reject(exchange, HttpStatus.FORBIDDEN, "FORBIDDEN", "Insufficient permissions");
            }
        }

        ServerHttpRequest mutated = request.mutate()
                .headers(headers -> {
                    headers.remove(USER_ID_HEADER);
                    headers.remove(USER_ROLE_HEADER);
                    user.ifPresent(u -> {
                        headers.set(USER_ID_HEADER, u.userId());
                        headers.set(USER_ROLE_HEADER, u.role());
                    });
                })
                .build();
        return chain.filter(exchange.mutate().request(mutated).build());
    }

    private Optional<AuthenticatedUser> authenticate(ServerHttpRequest request) {
        String header = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.regionMatches(true, 0, BEARER, 0, BEARER.length())) {
            return Optional.empty();
        }
        return jwtVerifier.verify(header.substring(BEARER.length()).trim());
    }

    private Mono<Void> reject(ServerWebExchange exchange, HttpStatus status, String code, String message) {
        var response = exchange.getResponse();
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String correlationId = response.getHeaders().getFirst(CorrelationIdGlobalFilter.HEADER);
        String body = "{\"success\":false,\"error\":{\"code\":\"" + code + "\",\"message\":\"" + message
                + "\",\"status\":" + status.value() + "},"
                + (correlationId != null ? "\"correlationId\":\"" + correlationId + "\"," : "")
                + "\"timestamp\":\"" + Instant.now() + "\"}";
        DataBuffer buffer = response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 10;
    }
}
