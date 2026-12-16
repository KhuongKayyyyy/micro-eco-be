package com.example.orderService.client;

import com.example.orderService.client.dto.CreatePaymentIntentRequest;
import com.example.orderService.client.dto.CreatePaymentIntentResponse;
import com.example.shared.exception.ExternalServiceException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Fallback invoked by the circuit breaker when PaymentService is unavailable
 * or failing. Surfaces a consistent {@link ExternalServiceException} (HTTP 502).
 */
@Component
public class PaymentClientFallback implements PaymentClient {

    private static final Logger log = LoggerFactory.getLogger(PaymentClientFallback.class);

    @Override
    public CreatePaymentIntentResponse createIntent(CreatePaymentIntentRequest request) {
        log.error("PaymentService unavailable - falling back for order {}",
                request != null ? request.getOrderId() : null);
        throw new ExternalServiceException("PaymentService is currently unavailable");
    }
}
