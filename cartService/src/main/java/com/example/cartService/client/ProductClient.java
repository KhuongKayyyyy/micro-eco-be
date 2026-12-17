package com.example.cartService.client;

import com.example.cartService.client.dto.ProductSnapshot;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Declarative HTTP client for ProductService. Calls are wrapped by a Resilience4j circuit breaker;
 * on failure {@link ProductClientFallbackFactory} translates the error.
 */
@FeignClient(
        name = "productService",
        url = "${clients.product.url:http://localhost:8080}",
        fallbackFactory = ProductClientFallbackFactory.class
)
public interface ProductClient {

    @GetMapping("/internal/v1/products/skus/{sku}")
    ProductSnapshot getSkuSnapshot(@PathVariable("sku") String sku);

    @GetMapping("/internal/v1/products/{productId}/snapshot")
    ProductSnapshot getProductSnapshot(@PathVariable("productId") String productId);
}
