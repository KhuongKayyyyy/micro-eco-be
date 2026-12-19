package com.example.inventoryService.service.impl;

import com.example.inventoryService.dto.*;
import com.example.inventoryService.entity.Inventory;
import com.example.inventoryService.entity.InventoryReservation;
import com.example.inventoryService.exception.InsufficientStockException;
import com.example.inventoryService.exception.InventoryNotFoundException;
import com.example.inventoryService.repository.InventoryRepository;
import com.example.inventoryService.repository.InventoryReservationRepository;
import com.example.inventoryService.service.InventoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class InventoryServiceImpl implements InventoryService {
    private final InventoryRepository inventoryRepository;
    private final InventoryReservationRepository reservationRepository;

    private static final int RESERVATION_EXPIRY_MINUTES = 15;

    @Override
    public InventoryResponse getByProductId(String productId) {
        Inventory inventory = inventoryRepository.findByProductId(productId)
                .orElseThrow(() -> new InventoryNotFoundException(productId));
        return toResponse(inventory);
    }

    @Override
    public InventoryResponse getBySku(String sku) {
        Inventory inventory = inventoryRepository.findBySku(sku)
                .orElseThrow(() -> new InventoryNotFoundException(sku));
        return toResponse(inventory);
    }

    @Override
    public StockBatchResponse getStockBatch(StockBatchRequest request) {
        List<StockBatchResponse.StockItem> items = inventoryRepository.findBySkuIn(request.getSkus()).stream()
                .map(inv -> StockBatchResponse.StockItem.builder()
                        .sku(inv.getSku())
                        .availableQuantity(inv.getAvailableQuantity())
                        .build())
                .toList();
        return StockBatchResponse.builder().items(items).build();
    }

    @Override
    @Transactional
    public ReservationResponse createReservation(ReservationRequest request) {
        List<ReservationResponse.ReservedItem> reservedItems = new ArrayList<>();
        String reservationId = UUID.randomUUID().toString();
        LocalDateTime expiresAt = LocalDateTime.now().plusMinutes(RESERVATION_EXPIRY_MINUTES);
        boolean allSuccess = true;

        for (ReservationRequest.ReservationItem item : request.getItems()) {
            Inventory inventory = inventoryRepository.findBySku(item.getSku()).orElse(null);

            ReservationResponse.ReservedItem.ReservedItemBuilder reservedItemBuilder =
                    ReservationResponse.ReservedItem.builder()
                            .sku(item.getSku())
                            .productId(item.getProductId())
                            .quantity(item.getQuantity());

            if (inventory == null) {
                reservedItemBuilder.success(false).failureReason("SKU not found");
                allSuccess = false;
            } else if (inventory.getAvailableQuantity() < item.getQuantity()) {
                reservedItemBuilder.success(false)
                        .failureReason("Insufficient stock. Available: " + inventory.getAvailableQuantity())
                        .availableQuantity(inventory.getAvailableQuantity());
                allSuccess = false;
            } else {
                // Reserve the stock
                inventory.setReservedQuantity(inventory.getReservedQuantity() + item.getQuantity());
                inventory.setAvailableQuantity(inventory.getTotalQuantity() - inventory.getReservedQuantity());
                inventory.setUpdatedAt(LocalDateTime.now());
                inventoryRepository.save(inventory);

                // Create reservation record
                InventoryReservation reservation = InventoryReservation.builder()
                        .id(reservationId + "-" + item.getSku())
                        .reservationId(reservationId)
                        .orderId(request.getOrderId())
                        .sku(item.getSku())
                        .productId(item.getProductId())
                        .quantity(item.getQuantity())
                        .status(InventoryReservation.ReservationStatus.PENDING)
                        .expiresAt(expiresAt)
                        .createdAt(LocalDateTime.now())
                        .build();
                reservationRepository.save(reservation);

                reservedItemBuilder.success(true);
            }

            reservedItems.add(reservedItemBuilder.build());
        }

        return ReservationResponse.builder()
                .reservationId(reservationId)
                .orderId(request.getOrderId())
                .status(allSuccess ? "SUCCESS" : "PARTIAL_FAILURE")
                .items(reservedItems)
                .expiresAt(expiresAt)
                .build();
    }

    @Override
    @Transactional
    public void confirmReservation(String reservationId) {
        List<InventoryReservation> reservations = reservationRepository.findByReservationId(reservationId);

        for (InventoryReservation reservation : reservations) {
            if (reservation.getStatus() == InventoryReservation.ReservationStatus.PENDING) {
                Inventory inventory = inventoryRepository.findBySku(reservation.getSku())
                        .orElseThrow(() -> new InventoryNotFoundException(reservation.getSku()));

                // Confirm = deduct from total and reserved
                inventory.setTotalQuantity(inventory.getTotalQuantity() - reservation.getQuantity());
                inventory.setReservedQuantity(inventory.getReservedQuantity() - reservation.getQuantity());
                inventory.setUpdatedAt(LocalDateTime.now());
                inventoryRepository.save(inventory);

                reservation.setStatus(InventoryReservation.ReservationStatus.CONFIRMED);
                reservation.setConfirmedAt(LocalDateTime.now());
                reservationRepository.save(reservation);
            }
        }
    }

    @Override
    @Transactional
    public void releaseReservation(String reservationId) {
        List<InventoryReservation> reservations = reservationRepository.findByReservationId(reservationId);

        for (InventoryReservation reservation : reservations) {
            if (reservation.getStatus() == InventoryReservation.ReservationStatus.PENDING) {
                Inventory inventory = inventoryRepository.findBySku(reservation.getSku())
                        .orElseThrow(() -> new InventoryNotFoundException(reservation.getSku()));

                // Release = return reserved quantity to available
                inventory.setReservedQuantity(inventory.getReservedQuantity() - reservation.getQuantity());
                inventory.setAvailableQuantity(inventory.getTotalQuantity() - inventory.getReservedQuantity());
                inventory.setUpdatedAt(LocalDateTime.now());
                inventoryRepository.save(inventory);

                reservation.setStatus(InventoryReservation.ReservationStatus.RELEASED);
                reservation.setReleasedAt(LocalDateTime.now());
                reservationRepository.save(reservation);
            }
        }
    }

    @Override
    @Transactional
    public InventoryResponse adjustInventory(String sku, InventoryAdjustRequest request) {
        Inventory inventory = inventoryRepository.findBySku(sku)
                .orElseThrow(() -> new InventoryNotFoundException(sku));

        int newTotal = inventory.getTotalQuantity() + request.getAdjustmentQuantity();
        if (newTotal < 0) {
            throw new InsufficientStockException(sku, Math.abs(request.getAdjustmentQuantity()), inventory.getTotalQuantity());
        }

        inventory.setTotalQuantity(newTotal);
        inventory.setAvailableQuantity(newTotal - inventory.getReservedQuantity());
        inventory.setUpdatedAt(LocalDateTime.now());

        return toResponse(inventoryRepository.save(inventory));
    }

    @Override
    @Transactional
    public void importInventory(InventoryImportRequest request) {
        for (InventoryImportRequest.ImportItem item : request.getItems()) {
            Inventory inventory = inventoryRepository.findBySku(item.getSku())
                    .orElse(Inventory.builder()
                            .sku(item.getSku())
                            .productId(item.getProductId())
                            .totalQuantity(0)
                            .reservedQuantity(0)
                            .availableQuantity(0)
                            .lowStockThreshold(item.getLowStockThreshold() != null ? item.getLowStockThreshold() : 10)
                            .createdAt(LocalDateTime.now())
                            .build());

            inventory.setTotalQuantity(inventory.getTotalQuantity() + item.getQuantity());
            inventory.setAvailableQuantity(inventory.getTotalQuantity() - inventory.getReservedQuantity());
            inventory.setUpdatedAt(LocalDateTime.now());

            if (item.getLowStockThreshold() != null) {
                inventory.setLowStockThreshold(item.getLowStockThreshold());
            }

            inventoryRepository.save(inventory);
        }
    }

    private InventoryResponse toResponse(Inventory inventory) {
        return InventoryResponse.builder()
                .sku(inventory.getSku())
                .productId(inventory.getProductId())
                .totalQuantity(inventory.getTotalQuantity())
                .reservedQuantity(inventory.getReservedQuantity())
                .availableQuantity(inventory.getAvailableQuantity())
                .inStock(inventory.getAvailableQuantity() > 0)
                .lowStock(inventory.getAvailableQuantity() <= inventory.getLowStockThreshold())
                .build();
    }
}
