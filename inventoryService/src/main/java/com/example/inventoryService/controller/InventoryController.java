package com.example.inventoryService.controller;

import com.example.inventoryService.dto.InventoryResponse;
import com.example.inventoryService.service.InventoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/inventory")
@RequiredArgsConstructor
public class InventoryController {
    private final InventoryService inventoryService;

    @GetMapping("/products/{productId}")
    public InventoryResponse getByProductId(@PathVariable String productId) {
        return inventoryService.getByProductId(productId);
    }

    @GetMapping("/skus/{sku}")
    public InventoryResponse getBySku(@PathVariable String sku) {
        return inventoryService.getBySku(sku);
    }
}
