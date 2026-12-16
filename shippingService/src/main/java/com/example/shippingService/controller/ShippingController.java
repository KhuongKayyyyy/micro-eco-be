package com.example.shippingService.controller;

import com.example.shippingService.service.ShippingService;
import com.example.shippingService.service.ShippingService.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequiredArgsConstructor
public class ShippingController {
    private final ShippingService shippingService;

    @GetMapping("/api/v1/shipping/fee-estimate")
    public FeeEstimateResponse estimateFee(@RequestParam(required = false) BigDecimal weight,
                                           @RequestParam(required = false) String province,
                                           @RequestParam(required = false) String district) {
        return shippingService.estimateFee(weight, province, district);
    }

    @GetMapping("/api/v1/shipping/providers")
    public List<ShippingProviderInfo> providers() {
        return shippingService.getProviders();
    }

    @GetMapping("/api/v1/shipping/tracking/{trackingCode}")
    public TrackingResponse tracking(@PathVariable String trackingCode) {
        return shippingService.track(trackingCode);
    }

    @PostMapping("/internal/v1/shipping/orders/{orderId}/create-shipment")
    public ShipmentStatusResponse createShipment(@PathVariable String orderId,
                                                 @RequestBody @Valid CreateShipmentRequest request) {
        return shippingService.createShipment(orderId, request);
    }

    @PostMapping("/internal/v1/shipping/orders/{orderId}/cancel-shipment")
    public ShipmentStatusResponse cancelShipment(@PathVariable String orderId) {
        return shippingService.cancelShipment(orderId);
    }

    @GetMapping("/internal/v1/shipping/orders/{orderId}/status")
    public ShipmentStatusResponse getStatus(@PathVariable String orderId) {
        return shippingService.getOrderStatus(orderId);
    }

    @PostMapping("/internal/v1/shipping/webhooks/{provider}")
    public ShipmentStatusResponse webhook(@PathVariable String provider,
                                          @RequestBody @Valid ShipmentWebhookRequest request) {
        return shippingService.handleWebhook(provider, request);
    }
}
