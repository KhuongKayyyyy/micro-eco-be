package com.example.orderService.repository;

import com.example.orderService.entity.OrderRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.util.List;
import java.util.Optional;

public interface OrderRepository extends MongoRepository<OrderRecord, String> {

    List<OrderRecord> findByUserId(String userId);

    List<OrderRecord> findByUserIdOrderByCreatedAtDesc(String userId);

    Page<OrderRecord> findByUserId(String userId, Pageable pageable);

    Optional<OrderRecord> findByIdempotencyKey(String idempotencyKey);

    /** True when the user has an order with the given status that contains the product. */
    @Query(value = "{ 'userId': ?0, 'status': ?1, 'items.productId': ?2 }", exists = true)
    boolean existsByUserAndStatusAndProduct(String userId, String status, String productId);
}
