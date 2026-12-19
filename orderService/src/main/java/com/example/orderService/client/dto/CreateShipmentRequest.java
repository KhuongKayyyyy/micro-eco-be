package com.example.orderService.client.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Builder
public class CreateShipmentRequest {
    private String provider;
    private String serviceLevel;
    private BigDecimal shippingFee;
    private BigDecimal codAmount;
}
