package com.example.productService.client;

import com.example.productService.client.dto.SearchIndexBatchRequest;
import com.example.productService.client.dto.SearchIndexProduct;
import com.example.productService.client.dto.SearchIndexResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Returns {@code null} (not indexed) when SearchService is down so product writes never fail.
 */
@Component
public class SearchClientFallback implements SearchClient {

    private static final Logger log = LoggerFactory.getLogger(SearchClientFallback.class);

    @Override
    public SearchIndexResponse indexProduct(SearchIndexProduct request) {
        log.warn("SearchService unavailable - product {} was not indexed", request.getProductId());
        return null;
    }

    @Override
    public SearchIndexResponse indexProductsBatch(SearchIndexBatchRequest request) {
        log.warn("SearchService unavailable - batch of {} products was not indexed",
                request.getProducts() != null ? request.getProducts().size() : 0);
        return null;
    }

    @Override
    public void deleteProduct(String productId) {
        log.warn("SearchService unavailable - product {} was not removed from the index", productId);
    }
}
