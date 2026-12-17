package com.example.productService.client;

import com.example.productService.client.dto.RatingSummary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Returns {@code null} (rating unknown) when ReviewService is down so the detail page never fails.
 */
@Component
public class ReviewClientFallback implements ReviewClient {

    private static final Logger log = LoggerFactory.getLogger(ReviewClientFallback.class);

    @Override
    public RatingSummary getRatingSummary(String productId) {
        log.warn("ReviewService unavailable - rating for product {} will be empty", productId);
        return null;
    }
}
