package com.example.productService.client;

import com.example.productService.client.dto.StockBatchRequest;
import com.example.productService.client.dto.StockBatchResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Declarative HTTP client for InventoryService (available stock per SKU).
 */
@FeignClient(
        name = "inventoryService",
        url = "${clients.inventory.url:http://localhost:8082}",
        fallback = InventoryClientFallback.class
)
public interface InventoryClient {

    @PostMapping("/internal/v1/inventory/skus/batch")
    StockBatchResponse getStockBatch(@RequestBody StockBatchRequest request);
}
