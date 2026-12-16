package com.example.paymentService.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Document(collection = "paymentIntents")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentIntentRecord {

    @Id
    private String id;

    private String orderId;
    private BigDecimal amount;
    private String currency;
    private String provider;
    private PaymentIntentStatus status;
    private String idempotencyKey;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
