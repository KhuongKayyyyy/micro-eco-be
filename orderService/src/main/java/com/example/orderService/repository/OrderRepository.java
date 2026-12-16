package com.example.orderService.repository;

import com.example.orderService.entity.OrderRecord;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface OrderRepository extends MongoRepository<OrderRecord, String> {

    List<OrderRecord> findByUserId(String userId);

    Optional<OrderRecord> findByIdempotencyKey(String idempotencyKey);
}
