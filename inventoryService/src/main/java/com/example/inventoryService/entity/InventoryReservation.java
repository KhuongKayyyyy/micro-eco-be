package com.example.inventoryService.entity;

import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

@Document(collection = "inventory_reservation")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InventoryReservation {
    @Id
    private String id;

    @Indexed
    private String orderId;

    @Indexed
    private String reservationId;

    private String sku;

    private String productId;

    private Integer quantity;

    private ReservationStatus status;

    private LocalDateTime expiresAt;

    private LocalDateTime createdAt;

    private LocalDateTime confirmedAt;

    private LocalDateTime releasedAt;

    public enum ReservationStatus {
        PENDING, CONFIRMED, RELEASED, EXPIRED
    }
}
