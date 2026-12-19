package com.example.productService.client;

import com.example.productService.client.dto.SearchIndexBatchRequest;
import com.example.productService.client.dto.SearchIndexProduct;
import com.example.productService.client.dto.SearchIndexResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Declarative HTTP client for SearchService (keeps the search index in sync with products).
 */
@FeignClient(
        name = "searchService",
        url = "${clients.search.url:http://localhost:8088}",
        fallback = SearchClientFallback.class
)
public interface SearchClient {

    @PostMapping("/internal/v1/search/index/products")
    SearchIndexResponse indexProduct(@RequestBody SearchIndexProduct request);

    @PostMapping("/internal/v1/search/index/products/batch")
    SearchIndexResponse indexProductsBatch(@RequestBody SearchIndexBatchRequest request);

    @DeleteMapping("/internal/v1/search/index/products/{productId}")
    void deleteProduct(@PathVariable("productId") String productId);
}
