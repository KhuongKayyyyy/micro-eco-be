package com.example.orderService.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class ShipmentResponse {
    private String orderId;
    private String trackingCode;
    private String provider;
    private String status;
}
