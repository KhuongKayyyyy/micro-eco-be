# Inventory Service (can them moi) - endpoint can co

## Public read API
1. `GET /api/v1/inventory/products/{productId}`
2. `GET /api/v1/inventory/skus/{sku}`

## Internal transaction API
1. `POST /internal/v1/inventory/reservations`
2. `POST /internal/v1/inventory/reservations/{reservationId}/confirm`
3. `POST /internal/v1/inventory/reservations/{reservationId}/release`
4. `PATCH /internal/v1/inventory/skus/{sku}/adjust`
5. `POST /internal/v1/inventory/import`

## Event
- Publish: `InventoryReserved`, `InventoryReservationFailed`, `InventoryReleased`, `InventoryAdjusted`.
