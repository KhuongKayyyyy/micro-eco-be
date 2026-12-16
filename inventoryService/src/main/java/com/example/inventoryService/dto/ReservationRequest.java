package com.example.inventoryService.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Data
public class ReservationRequest {
    @NotBlank
    private String orderId;

    @NotNull
    private List<ReservationItem> items;

    @Data
    public static class ReservationItem {
        @NotBlank
        private String sku;

        @NotBlank
        private String productId;

        @NotNull
        @Min(1)
        private Integer quantity;
    }
}
