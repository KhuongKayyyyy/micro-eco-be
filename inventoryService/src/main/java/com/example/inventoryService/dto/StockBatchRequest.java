package com.example.inventoryService.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Data
public class StockBatchRequest {
    @NotNull
    private List<String> skus;
}
