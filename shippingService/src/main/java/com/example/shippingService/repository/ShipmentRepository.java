package com.example.shippingService.repository;

import com.example.shippingService.entity.ShipmentRecord;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface ShipmentRepository extends MongoRepository<ShipmentRecord, String> {

    Optional<ShipmentRecord> findByOrderId(String orderId);

    Optional<ShipmentRecord> findByTrackingCode(String trackingCode);
}
