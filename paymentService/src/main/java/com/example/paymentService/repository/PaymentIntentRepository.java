package com.example.paymentService.repository;

import com.example.paymentService.entity.PaymentIntentRecord;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface PaymentIntentRepository extends MongoRepository<PaymentIntentRecord, String> {

    Optional<PaymentIntentRecord> findByIdempotencyKey(String idempotencyKey);
}
