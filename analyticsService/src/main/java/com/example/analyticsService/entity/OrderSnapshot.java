package com.example.analyticsService.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Document(collection = "analytics_order_snapshots")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderSnapshot {

    @Id
    private String id;

    private String orderId;
    private String userId;
    private String status;
    private BigDecimal total;
    private LocalDateTime createdAt;
}
