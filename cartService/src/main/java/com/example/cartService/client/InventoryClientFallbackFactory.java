package com.example.cartService.client;

import com.example.cartService.client.dto.StockBatchRequest;
import com.example.cartService.client.dto.StockBatchResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

/** Degrades gracefully: stock is reported as unknown (null) when InventoryService is down. */
@Component
public class InventoryClientFallbackFactory implements FallbackFactory<InventoryClient> {

    private static final Logger log = LoggerFactory.getLogger(InventoryClientFallbackFactory.class);

    @Override
    public InventoryClient create(Throwable cause) {
        return request -> {
            log.warn("InventoryService unavailable while loading stock, cart stock will be unknown: {}", cause.toString());
            return null;
        };
    }
}
