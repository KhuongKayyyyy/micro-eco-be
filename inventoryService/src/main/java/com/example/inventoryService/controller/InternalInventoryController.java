package com.example.inventoryService.controller;

import com.example.inventoryService.dto.*;
import com.example.inventoryService.service.InventoryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/internal/v1/inventory")
@RequiredArgsConstructor
public class InternalInventoryController {
    private final InventoryService inventoryService;

    @PostMapping("/skus/batch")
    public StockBatchResponse getStockBatch(@RequestBody @Valid StockBatchRequest request) {
        return inventoryService.getStockBatch(request);
    }

    @PostMapping("/reservations")
    @ResponseStatus(HttpStatus.CREATED)
    public ReservationResponse createReservation(@RequestBody @Valid ReservationRequest request) {
        return inventoryService.createReservation(request);
    }

    @PostMapping("/reservations/{reservationId}/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirmReservation(@PathVariable String reservationId) {
        inventoryService.confirmReservation(reservationId);
    }

    @PostMapping("/reservations/{reservationId}/release")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void releaseReservation(@PathVariable String reservationId) {
        inventoryService.releaseReservation(reservationId);
    }

    @PatchMapping("/skus/{sku}/adjust")
    public InventoryResponse adjustInventory(@PathVariable String sku,
                                             @RequestBody @Valid InventoryAdjustRequest request) {
        return inventoryService.adjustInventory(sku, request);
    }

    @PostMapping("/import")
    @ResponseStatus(HttpStatus.CREATED)
    public void importInventory(@RequestBody @Valid InventoryImportRequest request) {
        inventoryService.importInventory(request);
    }
}
