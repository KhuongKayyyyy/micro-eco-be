package com.example.productService.client;

import com.example.productService.client.dto.StockBatchRequest;
import com.example.productService.client.dto.StockBatchResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Returns {@code null} (stock unknown) when InventoryService is down so the detail page never fails.
 */
@Component
public class InventoryClientFallback implements InventoryClient {

    private static final Logger log = LoggerFactory.getLogger(InventoryClientFallback.class);

    @Override
    public StockBatchResponse getStockBatch(StockBatchRequest request) {
        log.warn("InventoryService unavailable - stock quantities will be empty");
        return null;
    }
}
