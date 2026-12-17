package com.example.orderService.client;

import com.example.orderService.client.dto.ReservationRequest;
import com.example.orderService.client.dto.ReservationResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Declarative HTTP client for InventoryService (stock reservations).
 */
@FeignClient(
        name = "inventoryService",
        url = "${clients.inventory.url:http://localhost:8082}",
        fallbackFactory = InventoryClientFallbackFactory.class
)
public interface InventoryClient {

    @PostMapping("/internal/v1/inventory/reservations")
    ReservationResponse reserve(@RequestBody ReservationRequest request);

    @PostMapping("/internal/v1/inventory/reservations/{reservationId}/confirm")
    void confirm(@PathVariable("reservationId") String reservationId);

    @PostMapping("/internal/v1/inventory/reservations/{reservationId}/release")
    void release(@PathVariable("reservationId") String reservationId);
}
