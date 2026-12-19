package com.example.orderService.client;

import com.example.orderService.client.dto.CreateShipmentRequest;
import com.example.orderService.client.dto.ShipmentResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/** Declarative HTTP client for ShippingService (shipment creation and cancellation). */
@FeignClient(
        name = "shippingService",
        url = "${clients.shipping.url:http://localhost:8085}",
        fallbackFactory = ShippingClientFallbackFactory.class
)
public interface ShippingClient {

    @PostMapping("/internal/v1/shipping/orders/{orderId}/create-shipment")
    ShipmentResponse createShipment(@PathVariable("orderId") String orderId, @RequestBody CreateShipmentRequest request);

    @PostMapping("/internal/v1/shipping/orders/{orderId}/cancel-shipment")
    ShipmentResponse cancelShipment(@PathVariable("orderId") String orderId);
}
