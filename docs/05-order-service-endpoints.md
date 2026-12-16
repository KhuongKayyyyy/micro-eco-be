# Order Service - endpoint can co

## Customer API
1. `POST /api/v1/orders/checkout` (idempotency-key bat buoc)
2. `GET /api/v1/orders`
3. `GET /api/v1/orders/{orderId}`
4. `POST /api/v1/orders/{orderId}/cancel`
5. `POST /api/v1/orders/{orderId}/confirm-received`
6. `GET /api/v1/orders/{orderId}/timeline`

## Admin API
1. `GET /api/v1/admin/orders`
2. `PATCH /api/v1/admin/orders/{orderId}/status`
3. `POST /api/v1/admin/orders/{orderId}/manual-refund`

## Internal API
1. `GET /internal/v1/orders/{orderId}/snapshot`
2. `PATCH /internal/v1/orders/{orderId}/payment-status`
3. `PATCH /internal/v1/orders/{orderId}/shipping-status`

## Trang thai don hang de dung nhat
- `PENDING_PAYMENT -> PAID -> PACKING -> SHIPPING -> DELIVERED`
- Nhanh huy/hoan: `CANCELED`, `REFUND_PENDING`, `REFUNDED`.
