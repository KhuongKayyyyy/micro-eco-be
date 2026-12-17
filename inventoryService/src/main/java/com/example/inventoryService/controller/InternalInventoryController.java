package com.example.inventoryService.controller;

import com.example.inventoryService.dto.*;
import com.example.inventoryService.service.InventoryService;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(name = "Internal - Inventory", description = "Service-to-service APIs for stock lookup, reservations and adjustments (cart, order, admin tooling). Not exposed through the gateway (blocked by the API gateway).")
@RequestMapping("/internal/v1/inventory")
@RequiredArgsConstructor
public class InternalInventoryController {
    private final InventoryService inventoryService;

    @Operation(summary = "Get stock for a batch of SKUs", description = "Body: { skus: [...] }. Returns the available stock of each requested SKU in one call.")
    @ApiResponse(responseCode = "400", description = "Invalid request body")
    @PostMapping("/skus/batch")
    public StockBatchResponse getStockBatch(@RequestBody @Valid StockBatchRequest request) {
        return inventoryService.getStockBatch(request);
    }

    @Operation(summary = "Create a stock reservation", description = "Reserves stock for the SKUs of an order. Always returns 201; if any SKU is unknown or lacks stock, the response status is PARTIAL_FAILURE and per-item failureReason is set.")
    @ApiResponse(responseCode = "201", description = "Reservation processed (check status and per-item success)")
    @ApiResponse(responseCode = "400", description = "Invalid request body")
    @PostMapping("/reservations")
    @ResponseStatus(HttpStatus.CREATED)
    public ReservationResponse createReservation(@RequestBody @Valid ReservationRequest request) {
        return inventoryService.createReservation(request);
    }

    @Operation(summary = "Confirm a reservation", description = "Converts the reservation into a permanent stock deduction (order paid or confirmed).")
    @ApiResponse(responseCode = "204", description = "Reservation confirmed")
    @ApiResponse(responseCode = "404", description = "Reservation or inventory not found")
    @PostMapping("/reservations/{reservationId}/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirmReservation(@Parameter(description = "Reservation id") @PathVariable String reservationId) {
        inventoryService.confirmReservation(reservationId);
    }

    @Operation(summary = "Release a reservation", description = "Returns the reserved stock to the available pool (order cancelled or expired).")
    @ApiResponse(responseCode = "204", description = "Reservation released")
    @ApiResponse(responseCode = "404", description = "Reservation or inventory not found")
    @PostMapping("/reservations/{reservationId}/release")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void releaseReservation(@Parameter(description = "Reservation id") @PathVariable String reservationId) {
        inventoryService.releaseReservation(reservationId);
    }

    @Operation(summary = "Adjust stock of a SKU", description = "Adds or subtracts a quantity of stock manually. A negative adjustment cannot exceed the current total quantity.")
    @ApiResponse(responseCode = "404", description = "SKU not found")
    @ApiResponse(responseCode = "409", description = "Insufficient stock: the negative adjustment exceeds the current total quantity (error code INSUFFICIENT_STOCK)")
    @ApiResponse(responseCode = "400", description = "Invalid request body")
    @ApiResponse(responseCode = "404", description = "Inventory not found for the SKU")
    @PatchMapping("/skus/{sku}/adjust")
    public InventoryResponse adjustInventory(@Parameter(description = "SKU code") @PathVariable String sku,
                                             @RequestBody @Valid InventoryAdjustRequest request) {
        return inventoryService.adjustInventory(sku, request);
    }

    @Operation(summary = "Import inventory", description = "Bulk-imports stock quantities for SKUs.")
    @ApiResponse(responseCode = "201", description = "Inventory imported")
    @ApiResponse(responseCode = "400", description = "Invalid request body")
    @PostMapping("/import")
    @ResponseStatus(HttpStatus.CREATED)
    public void importInventory(@RequestBody @Valid InventoryImportRequest request) {
        inventoryService.importInventory(request);
    }
}
