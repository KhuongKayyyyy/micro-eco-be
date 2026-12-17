package com.example.inventoryService.controller;

import com.example.inventoryService.dto.InventoryResponse;
import com.example.inventoryService.service.InventoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(name = "Inventory", description = "Stock information for products and SKUs.")
@SecurityRequirement(name = "bearerAuth")
@RequestMapping("/api/v1/inventory")
@RequiredArgsConstructor
public class InventoryController {
    private final InventoryService inventoryService;

    @Operation(summary = "Get inventory by product", description = "Returns stock quantities for a product.")
    @ApiResponse(responseCode = "404", description = "Inventory not found for the product")
    @GetMapping("/products/{productId}")
    public InventoryResponse getByProductId(@Parameter(description = "Product id") @PathVariable String productId) {
        return inventoryService.getByProductId(productId);
    }

    @Operation(summary = "Get inventory by SKU", description = "Returns stock quantities for a SKU.")
    @ApiResponse(responseCode = "404", description = "Inventory not found for the SKU")
    @GetMapping("/skus/{sku}")
    public InventoryResponse getBySku(@Parameter(description = "SKU code") @PathVariable String sku) {
        return inventoryService.getBySku(sku);
    }
}
