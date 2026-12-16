package com.example.paymentService.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Document(collection = "payments")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentRecord {

    @Id
    private String id;

    private String orderId;
    private BigDecimal amount;
    private String currency;
    private String provider;
    private PaymentStatus status;
    private String transactionId;
    private String gatewayReference;
    private String webhookProvider;
    private String refundReason;
    private List<String> idempotencyKeys;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
