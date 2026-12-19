package com.example.inventoryService.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
public class ReservationResponse {
    private String reservationId;
    private String orderId;
    private String status;
    private List<ReservedItem> items;
    private LocalDateTime expiresAt;

    @Data
    @Builder
    public static class ReservedItem {
        private String sku;
        private String productId;
        private Integer quantity;
        private Boolean success;
        private String failureReason;
        /** Units available when the reservation of this SKU failed for lack of stock; null otherwise. */
        private Integer availableQuantity;
    }
}
