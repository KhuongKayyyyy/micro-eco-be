package com.example.inventoryService.repository;

import com.example.inventoryService.entity.InventoryReservation;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface InventoryReservationRepository extends MongoRepository<InventoryReservation, String> {
    List<InventoryReservation> findByReservationId(String reservationId);
    Optional<InventoryReservation> findByOrderIdAndSku(String orderId, String sku);
    List<InventoryReservation> findByOrderId(String orderId);
    List<InventoryReservation> findByStatusAndExpiresAtBefore(InventoryReservation.ReservationStatus status, LocalDateTime time);
}
