package com.example.inventoryService.exception;

import com.example.shared.exception.ApplicationException;
import org.springframework.http.HttpStatus;

/** Maps to HTTP 409 with error code INSUFFICIENT_STOCK through the shared GlobalExceptionHandler. */
public class InsufficientStockException extends ApplicationException {
    private final String sku;
    private final Integer requested;
    private final Integer available;

    public InsufficientStockException(String sku, Integer requested, Integer available) {
        super(String.format("Insufficient stock for SKU %s. Requested: %d, Available: %d", sku, requested, available),
                HttpStatus.CONFLICT, "INSUFFICIENT_STOCK");
        this.sku = sku;
        this.requested = requested;
        this.available = available;
    }

    public String getSku() {
        return sku;
    }

    public Integer getRequested() {
        return requested;
    }

    public Integer getAvailable() {
        return available;
    }
}
