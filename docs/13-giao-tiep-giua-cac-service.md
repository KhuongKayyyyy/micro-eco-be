# Giao tiep giua cac service

## Luong nghiep vu chinh (checkout)
1. `cart-service` khoa gio hang -> tao snapshot checkout.
2. `order-service` goi `inventory-service` reserve stock.
3. Neu reserve ok -> `payment-service` tao payment intent/capture.
4. Payment thanh cong -> `order-service` chuyen `PAID`, phat event.
5. `shipping-service` tao shipment.
6. `notification-service` gui email/sms/push.
7. `analytics-service` nhan event de cap nhat KPI.

## Kieu giao tiep
- **Sync REST/gRPC**: truy van can phan hoi ngay (profile, product snapshot, shipping fee).
- **Async event bus**: side-effect va eventual consistency.

## Event contract de dung
- `OrderPlaced`
- `InventoryReserved` / `InventoryReservationFailed`
- `PaymentSucceeded` / `PaymentFailed` / `PaymentRefunded`
- `OrderStatusChanged`
- `ShipmentCreated` / `ShipmentDelivered`
- `ReviewCreated`

## Reliability pattern
- Outbox pattern tai service phat event.
- Consumer idempotent (check eventId).
- Retry exponential backoff + dead-letter queue.
