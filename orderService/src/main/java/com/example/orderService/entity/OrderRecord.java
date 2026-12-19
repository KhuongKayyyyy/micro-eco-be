package com.example.orderService.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Document(collection = "orders")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderRecord {

    @Id
    private String id;

    private String userId;
    private List<OrderItemRecord> items;
    private BigDecimal subtotal;
    private BigDecimal shippingFee;
    private BigDecimal discount;
    private BigDecimal total;
    private String shippingAddressId;
    private String paymentMethod;
    private OrderStatus status;
    private PaymentStatus paymentStatus;
    private ShippingStatus shippingStatus;
    private String idempotencyKey;
    private String reservationId;
    private String note;
    private String shippingProvider;
    private String trackingCode;
    private List<OrderTimelineEvent> timeline;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
