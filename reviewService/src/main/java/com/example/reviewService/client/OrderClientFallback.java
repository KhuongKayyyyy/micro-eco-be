package com.example.reviewService.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Fallback used when OrderService is unavailable: the purchase is treated as not verified.
 */
@Component
public class OrderClientFallback implements OrderClient {

    private static final Logger log = LoggerFactory.getLogger(OrderClientFallback.class);

    @Override
    public PurchasedResponse hasPurchased(String userId, String productId) {
        log.warn("OrderService unavailable - treating purchase of product {} by user {} as unverified", productId, userId);
        return new PurchasedResponse(false);
    }
}
