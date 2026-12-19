package com.example.cartService.client;

import com.example.cartService.client.dto.StockBatchRequest;
import com.example.cartService.client.dto.StockBatchResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Declarative HTTP client for InventoryService (stock lookup for cart items).
 * On failure {@link InventoryClientFallbackFactory} returns null so the cart can still be shown.
 */
@FeignClient(
        name = "inventoryService",
        url = "${clients.inventory.url:http://localhost:8082}",
        fallbackFactory = InventoryClientFallbackFactory.class
)
public interface InventoryClient {

    @PostMapping("/internal/v1/inventory/skus/batch")
    StockBatchResponse getStockBatch(@RequestBody StockBatchRequest request);
}
