package com.example.orderService.client.dto;

import lombok.Data;

import java.util.List;

@Data
public class ReservationResponse {
    private String reservationId;
    private String orderId;
    private String status;
    private List<Item> items;

    @Data
    public static class Item {
        private String sku;
        private String productId;
        private Integer quantity;
        private Boolean success;
        private String failureReason;
        private Integer availableQuantity;
    }
}
