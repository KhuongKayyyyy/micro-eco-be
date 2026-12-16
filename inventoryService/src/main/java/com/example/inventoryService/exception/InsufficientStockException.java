package com.example.inventoryService.exception;

public class InsufficientStockException extends RuntimeException {
    private final String sku;
    private final Integer requested;
    private final Integer available;

    public InsufficientStockException(String sku, Integer requested, Integer available) {
        super(String.format("Insufficient stock for SKU %s. Requested: %d, Available: %d", sku, requested, available));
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
