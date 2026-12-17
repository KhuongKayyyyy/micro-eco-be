package com.example.productService.client.dto;

import lombok.Data;

import java.util.List;

@Data
public class StockBatchResponse {
    private List<StockItem> items;

    @Data
    public static class StockItem {
        private String sku;
        private Integer availableQuantity;
    }
}
