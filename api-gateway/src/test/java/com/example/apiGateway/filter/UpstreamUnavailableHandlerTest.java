package com.example.apiGateway.filter;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;

import java.net.ConnectException;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class UpstreamUnavailableHandlerTest {

    private final UpstreamUnavailableHandler handler = new UpstreamUnavailableHandler();

    @Test
    void connectionRefusedOnDocsRouteReturns503Json() {
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/v3/api-docs/cart"));

        handler.handle(exchange, new RuntimeException("wrapped", new ConnectException("refused"))).block();

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, exchange.getResponse().getStatusCode());
        assertEquals("{\"status\":503,\"error\":\"Service Unavailable\",\"message\":\"cart API docs are unavailable\"}",
                exchange.getResponse().getBodyAsString().block());
    }

    @Test
    void timeoutOnApiRouteReturns503() {
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/v1/orders"));

        handler.handle(exchange, new TimeoutException("slow")).block();

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, exchange.getResponse().getStatusCode());
    }

    @Test
    void otherErrorsAreLeftToTheDefaultHandler() {
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/v1/orders"));

        assertThrows(IllegalStateException.class,
                () -> handler.handle(exchange, new IllegalStateException("boom")).block());
    }
}
