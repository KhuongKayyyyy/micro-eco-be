package com.example.apiGateway.filter;

import org.springframework.boot.web.reactive.error.ErrorWebExceptionHandler;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeoutException;

/**
 * Turns upstream connection failures and timeouts into 503 Service Unavailable with a small JSON body.
 * Everything else (401/403 from the auth filter, 404, 429, ...) is left to the default error handling.
 */
@Component
@Order(-2)
public class UpstreamUnavailableHandler implements ErrorWebExceptionHandler {

    private static final String DOCS_PREFIX = "/v3/api-docs/";

    @Override
    public Mono<Void> handle(ServerWebExchange exchange, Throwable ex) {
        ServerHttpResponse response = exchange.getResponse();
        if (!isUpstreamUnavailable(ex) || response.isCommitted()) {
            return Mono.error(ex);
        }
        response.setStatusCode(HttpStatus.SERVICE_UNAVAILABLE);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        byte[] body = body(exchange.getRequest().getPath().value()).getBytes(StandardCharsets.UTF_8);
        DataBuffer buffer = response.bufferFactory().wrap(body);
        return response.writeWith(Mono.just(buffer));
    }

    static boolean isUpstreamUnavailable(Throwable ex) {
        for (Throwable t = ex; t != null; t = t.getCause() == t ? null : t.getCause()) {
            if (t instanceof ConnectException || t instanceof NoRouteToHostException
                    || t instanceof UnknownHostException || t instanceof TimeoutException
                    || t.getClass().getName().equals("io.netty.channel.ConnectTimeoutException")
                    || t.getClass().getName().equals("io.netty.handler.timeout.ReadTimeoutException")) {
                return true;
            }
        }
        return false;
    }

    static String body(String path) {
        String message = "Upstream service is unavailable";
        if (path.startsWith(DOCS_PREFIX)) {
            String svc = path.substring(DOCS_PREFIX.length()).replaceAll("[^A-Za-z0-9-]", "");
            message = svc + " API docs are unavailable";
        }
        return "{\"status\":503,\"error\":\"Service Unavailable\",\"message\":\"" + message + "\"}";
    }
}
