package com.example.orderService.client;

import com.example.orderService.client.dto.ProductSnapshot;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Declarative HTTP client for ProductService. The order service takes every price from here,
 * never from the request body.
 */
@FeignClient(
        name = "productService",
        url = "${clients.product.url:http://localhost:8080}",
        fallbackFactory = ProductClientFallbackFactory.class
)
public interface ProductClient {

    @GetMapping("/internal/v1/products/skus/{sku}")
    ProductSnapshot getSkuSnapshot(@PathVariable("sku") String sku);
}
