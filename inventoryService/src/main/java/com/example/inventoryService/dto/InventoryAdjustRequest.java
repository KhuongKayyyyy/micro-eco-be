package com.example.inventoryService.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class InventoryAdjustRequest {
    @NotNull
    private Integer adjustmentQuantity; // positive to add, negative to subtract

    @NotBlank
    private String reason; // IMPORT, SALE, RETURN, DAMAGE, CORRECTION

    private String referenceId; // orderId, importId, etc.
}
