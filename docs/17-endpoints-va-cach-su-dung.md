# Endpoints, service, va cach su dung

## 1. User service
- `POST /api/v1/auth/register`, `login`, `refresh-token`, `logout`, `forgot-password`, `reset-password`, `verify-otp`
- `GET/PUT /api/v1/users/me`, `PATCH /api/v1/users/me/avatar`, `PATCH /api/v1/users/me/password`
- `GET/POST/PUT/DELETE /api/v1/users/me/addresses...`
- `GET /api/v1/admin/users`, `GET /api/v1/admin/users/{userId}`, `PATCH /api/v1/admin/users/{userId}/status`
- `GET /internal/v1/users/{userId}/summary`, `POST /internal/v1/users/batch-summary`

## 2. Product service
- `POST /products`, `GET /products`, `GET /products/search`, `GET /products/suggest`, `GET /products/compare`
- `GET /products/{id}`, `GET /products/{id}/detail`, `PUT /products/{id}`, `PATCH /products/{id}/status`, `DELETE /products/{id}`
- `GET /products/highest-price`
- `POST /internal/v1/products/batch-ids`, `GET /internal/v1/products/{productId}/snapshot`

## 3. Cart service
- `GET /api/v1/cart`
- `POST/PUT/DELETE /api/v1/cart/items...`
- `POST /api/v1/cart/apply-voucher`, `DELETE /api/v1/cart/voucher`
- `POST /api/v1/cart/select-shipping-address`, `GET /api/v1/cart/preview-checkout`
- Guest cart: `/api/v1/guest-cart/...`
- Internal: `/internal/v1/cart/{userId}/lock-for-checkout`, `/release-lock`, `/snapshot`

## 4. Inventory service
- `GET /api/v1/inventory/products/{productId}`, `GET /api/v1/inventory/skus/{sku}`
- Internal: reserve, confirm, release, adjust, import

## 5. Order service
- Customer: `POST /api/v1/orders/checkout`, `GET /api/v1/orders`, `GET /api/v1/orders/{orderId}`
- `POST /api/v1/orders/{orderId}/cancel`, `POST /api/v1/orders/{orderId}/confirm-received`, `GET /api/v1/orders/{orderId}/timeline`
- Admin: `GET /api/v1/admin/orders`, `PATCH /api/v1/admin/orders/{orderId}/status`, `POST /api/v1/admin/orders/{orderId}/manual-refund`
- Internal: snapshot, payment-status, shipping-status

## 6. Payment service
- Customer: `POST /api/v1/payments/intents`, `POST /api/v1/payments/intents/{paymentIntentId}/confirm`, `GET /api/v1/payments/{paymentId}`
- Internal: create, capture, cancel, refund, webhook
- Bat buoc `Idempotency-Key` cho create/capture/refund

## 7. Shipping service
- Public: `GET /api/v1/shipping/fee-estimate`, `GET /api/v1/shipping/providers`, `GET /api/v1/shipping/tracking/{trackingCode}`
- Internal: create-shipment, cancel-shipment, status, webhook

## 8. Review service
- `POST/PUT/DELETE /api/v1/reviews...`
- `GET /api/v1/products/{productId}/reviews`
- `POST /api/v1/reviews/{reviewId}/vote-helpful`, `.../report`
- Admin: approve/reject
- Internal: rating-summary, verify-purchase

## 9. Search service
- `GET /api/v1/search/products`, `GET /api/v1/search/suggest`
- `GET /api/v1/search/trending-keywords`, `GET /api/v1/search/filter-metadata`
- Internal: index, delete index, reindex full

## 10. Notification service
- Internal send email/sms/push
- `POST /internal/v1/notifications/templates/render`
- `GET /internal/v1/notifications/{messageId}/status`
- Admin template CRUD: `/api/v1/admin/notification-templates`

## 11. Analytics service
- Internal ingest: events, order snapshots, product snapshots
- Admin dashboard: KPI overview, revenue, top products, conversion funnel, search keywords

## Cach dung nhanh
1. Dang ky/login user de lay `X-User-Id`.
2. Them san pham vao cart, xac dinh shipping address, preview checkout.
3. Goi checkout voi `Idempotency-Key`.
4. Order service se chuyen luong sang payment va shipping qua internal API.
5. Review/search/analytics/notification chay theo event hoac internal snapshot.
