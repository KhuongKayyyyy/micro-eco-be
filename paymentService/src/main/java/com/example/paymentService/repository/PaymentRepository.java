package com.example.paymentService.repository;

import com.example.paymentService.entity.PaymentRecord;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface PaymentRepository extends MongoRepository<PaymentRecord, String> {

    Optional<PaymentRecord> findByIdempotencyKeysContaining(String idempotencyKey);

    Optional<PaymentRecord> findByOrderId(String orderId);

    Optional<PaymentRecord> findByGatewayReference(String gatewayReference);
}
