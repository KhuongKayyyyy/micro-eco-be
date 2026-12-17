package com.example.inventoryService.exception;

import com.example.shared.exception.NotFoundException;

public class InventoryNotFoundException extends NotFoundException {
    public InventoryNotFoundException(String sku) {
        super("Inventory not found for SKU: " + sku);
    }
}
