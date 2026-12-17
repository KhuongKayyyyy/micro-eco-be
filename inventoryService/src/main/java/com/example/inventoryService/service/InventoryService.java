package com.example.inventoryService.service;

import com.example.inventoryService.dto.*;

public interface InventoryService {
    InventoryResponse getByProductId(String productId);

    InventoryResponse getBySku(String sku);

    StockBatchResponse getStockBatch(StockBatchRequest request);

    ReservationResponse createReservation(ReservationRequest request);

    void confirmReservation(String reservationId);

    void releaseReservation(String reservationId);

    InventoryResponse adjustInventory(String sku, InventoryAdjustRequest request);

    void importInventory(InventoryImportRequest request);
}
