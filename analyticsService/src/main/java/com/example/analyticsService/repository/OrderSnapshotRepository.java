package com.example.analyticsService.repository;

import com.example.analyticsService.entity.OrderSnapshot;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface OrderSnapshotRepository extends MongoRepository<OrderSnapshot, String> {

    Optional<OrderSnapshot> findByOrderId(String orderId);
}
