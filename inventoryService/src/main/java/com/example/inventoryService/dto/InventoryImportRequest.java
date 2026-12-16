package com.example.inventoryService.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Data
public class InventoryImportRequest {
    @NotNull
    private List<ImportItem> items;

    private String batchId;

    private String notes;

    @Data
    public static class ImportItem {
        @NotBlank
        private String sku;

        @NotBlank
        private String productId;

        @NotNull
        @Min(1)
        private Integer quantity;

        @Min(0)
        private Integer lowStockThreshold;
    }
}
