package com.example.orderService.client;

import com.example.orderService.client.dto.CreatePaymentIntentRequest;
import com.example.orderService.client.dto.CreatePaymentIntentResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Declarative HTTP client for PaymentService. Calls are wrapped by a
 * Resilience4j circuit breaker (see {@code spring.cloud.openfeign.circuitbreaker}
 * and {@code resilience4j.*} in application.properties); on failure the
 * {@link PaymentClientFallback} is invoked.
 */
@FeignClient(
        name = "paymentService",
        url = "${clients.payment.url:http://localhost:8084}",
        fallback = PaymentClientFallback.class
)
public interface PaymentClient {

    @PostMapping("/api/v1/payments/intents")
    CreatePaymentIntentResponse createIntent(@RequestBody CreatePaymentIntentRequest request);
}
