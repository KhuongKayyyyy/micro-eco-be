package com.example.paymentService.client;

import com.example.shared.exception.ExternalServiceException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

/** Surfaces any OrderService failure as {@link ExternalServiceException} (502). */
@Component
public class OrderClientFallbackFactory implements FallbackFactory<OrderClient> {

    private static final Logger log = LoggerFactory.getLogger(OrderClientFallbackFactory.class);

    @Override
    public OrderClient create(Throwable cause) {
        return (orderId, request) -> {
            log.warn("OrderService unavailable (payment status {} for order {}): {}",
                    request.paymentStatus(), orderId, cause.toString());
            throw new ExternalServiceException("OrderService is currently unavailable", cause);
        };
    }
}
