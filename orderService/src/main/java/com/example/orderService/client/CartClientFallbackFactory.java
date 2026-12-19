package com.example.orderService.client;

import com.example.orderService.client.dto.RemovePurchasedRequest;
import com.example.shared.exception.ExternalServiceException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

/** Surfaces any CartService failure as {@link ExternalServiceException}; callers decide whether it is fatal. */
@Component
public class CartClientFallbackFactory implements FallbackFactory<CartClient> {

    private static final Logger log = LoggerFactory.getLogger(CartClientFallbackFactory.class);

    @Override
    public CartClient create(Throwable cause) {
        return new CartClient() {
            @Override
            public void removePurchased(String userId, RemovePurchasedRequest request) {
                log.warn("CartService unavailable (remove purchased lines of user {}): {}", userId, cause.toString());
                throw new ExternalServiceException("CartService is currently unavailable", cause);
            }
        };
    }
}
