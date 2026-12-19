package com.example.shippingService.controller;

import com.example.shippingService.service.ShippingService;
import com.example.shippingService.service.ShippingService.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(name = "Internal - Shipping", description = "Service-to-service endpoints of shippingService (called by orderService and carriers). Blocked by the API gateway.")
@RequiredArgsConstructor
public class InternalShippingController {
    private final ShippingService shippingService;

    @Operation(summary = "Create a shipment for an order", description = "Service-to-service only; blocked by the API gateway. Creates a shipment with status CREATED. A tracking code is generated when not provided. Idempotent per order: if an active shipment already exists it is returned unchanged.")
    @ApiResponse(responseCode = "400", description = "Validation failed")
    @PostMapping("/internal/v1/shipping/orders/{orderId}/create-shipment")
    public ShipmentStatusResponse createShipment(@Parameter(description = "Order id") @PathVariable String orderId,
                                                 @RequestBody @Valid CreateShipmentRequest request) {
        return shippingService.createShipment(orderId, request);
    }

    @Operation(summary = "Cancel the shipment of an order", description = "Service-to-service only; blocked by the API gateway. Marks the shipment CANCELED.")
    @ApiResponse(responseCode = "404", description = "Shipment not found for the order")
    @PostMapping("/internal/v1/shipping/orders/{orderId}/cancel-shipment")
    public ShipmentStatusResponse cancelShipment(@Parameter(description = "Order id") @PathVariable String orderId) {
        return shippingService.cancelShipment(orderId);
    }

    @Operation(summary = "Get the shipment status of an order", description = "Service-to-service only; blocked by the API gateway.")
    @ApiResponse(responseCode = "404", description = "Shipment not found for the order")
    @GetMapping("/internal/v1/shipping/orders/{orderId}/status")
    public ShipmentStatusResponse getStatus(@Parameter(description = "Order id") @PathVariable String orderId) {
        return shippingService.getOrderStatus(orderId);
    }

    @Operation(summary = "Carrier webhook", description = "Service-to-service only; blocked by the API gateway. Applies a carrier status update to the shipment matching the tracking code.")
    @ApiResponse(responseCode = "400", description = "Validation failed or unknown status")
    @ApiResponse(responseCode = "404", description = "Shipment not found for the tracking code")
    @PostMapping("/internal/v1/shipping/webhooks/{provider}")
    public ShipmentStatusResponse webhook(@Parameter(description = "Shipping provider code") @PathVariable String provider,
                                          @RequestBody @Valid ShipmentWebhookRequest request) {
        return shippingService.handleWebhook(provider, request);
    }
}
