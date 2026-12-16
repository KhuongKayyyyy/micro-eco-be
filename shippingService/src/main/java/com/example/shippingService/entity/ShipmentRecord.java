package com.example.shippingService.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Document(collection = "shipments")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ShipmentRecord {

    @Id
    private String id;

    private String orderId;
    private String provider;
    private String serviceLevel;
    private String trackingCode;
    private LocalDate eta;
    private BigDecimal shippingFee;
    private BigDecimal codAmount;
    private ShipmentStatus status;
    private List<ShipmentEvent> events;
}
