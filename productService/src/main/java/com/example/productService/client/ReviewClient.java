package com.example.productService.client;

import com.example.productService.client.dto.RatingSummary;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Declarative HTTP client for ReviewService (rating aggregate per product).
 */
@FeignClient(
        name = "reviewService",
        url = "${clients.review.url:http://localhost:8087}",
        fallback = ReviewClientFallback.class
)
public interface ReviewClient {

    @GetMapping("/internal/v1/reviews/products/{productId}/rating-summary")
    RatingSummary getRatingSummary(@PathVariable("productId") String productId);
}
