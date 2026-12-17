> Update: new endpoints `POST /internal/v1/inventory/skus/batch` (body `{skus:[..]}` -> `{items:[{sku, availableQuantity}]}`)
> and `POST /api/v1/auth/guest-token` (-> `{guestId, accessToken, expiresIn}`). `POST /api/v1/orders/checkout` now ignores
> client `unitPrice`/`productName` (deprecated, optional); prices come from productService SKU snapshots.
> Auth responses now include `role` and `expiresIn`.
>
> ### Gateway (port 8000) access rules
> | Path | Access |
> |---|---|
> | `/internal/**` | always 404 |
> | GET catalog: `/api/v1/products/**`, `/api/v1/brands/**`, `/brand/**`, `/product-categories/**`, `/articles/**`, `/api/v1/search/**`, review lists | public |
> | `/api/v1/auth/**` (register, login, refresh-token, guest-token) | public |
> | `/api/v1/cart/**`, `/api/v1/guest-cart/**` | USER or GUEST |
> | `/api/v1/admin/**`, non-GET catalog writes | ADMIN |
> | everything else | USER |
>
> Gateway strips client `X-User-Id`/`X-User-Role` and sets them from the JWT. Routes: product 8080, cart 8081, inventory 8082, order 8083,
> payment 8084, shipping 8085, user 8086, review 8087, search 8088.

# 02 — Endpoints (from controllers)

Format: `METHOD path` — `Controller.java:line`. Headers: U = `X-User-Id`, I = `Idempotency-Key`, G = `X-Cart-Token`.

## productService (8080) — package `com.example.productService.controller`
**ProductController** `@RequestMapping("/api/v1/products")`
- POST `` :18 · GET `` :23 · GET `/highest-price` :28 · GET `/search` :34 · GET `/suggest` :39 · GET `/compare` :44
- GET `/{id}` :49 · GET `/{id}/detail` :54 · PUT `/{id}` :59 · PATCH `/{id}/status` :65 · DELETE `/{id}` :71

**BrandController** `/brand` — POST :18 · GET :23 · GET `/{id}` :30 · GET `/by-category/{categoryId}` :35
**ProductCategoryController** `/product-categories` — POST :17 · GET :22 · GET `/{id}` :27 · GET `/byParent/{parentId}` :32 · GET `/rootCategory` :37 · PUT `/{id}` :42 · DELETE `/{id}` :48
**ArticleController** `/articles` — POST :25 · GET :30 · GET `/by-category/{categoryId}` :35 · GET `/{id}` :40 · PUT `/{id}` :45 · DELETE `/{id}` :51
**InternalProductController** `/internal/v1/products` — POST `/batch-ids` :19 · GET `/{productId}/snapshot` :24

## cartService (8081)
**CartController** `/api/v1/cart` (U on all) — GET :16 · POST `/items` :21 · PUT `/items/{itemId}` :28 · DELETE `/items/{itemId}` :35 · DELETE `/items` :42 · POST `/apply-voucher` :48 · DELETE `/voucher` :54 · POST `/select-shipping-address` :60 · GET `/preview-checkout` :66
**GuestCartController** `/api/v1/guest-cart` — GET `/{cartToken}` :16 · POST `/items` (G) :21 · POST `/merge-to-user` (G+U) :28
**InternalCartController** `/internal/v1/cart` — POST `/{userId}/lock-for-checkout` :15 · POST `/{userId}/release-lock` :21 · GET `/{userId}/snapshot` :27

## inventoryService (8082)
**InventoryController** `/api/v1/inventory` — GET `/products/{productId}` :14 · GET `/skus/{sku}` :19
**InternalInventoryController** `/internal/v1/inventory` — POST `/reservations` :16 · POST `/reservations/{reservationId}/confirm` :22 · POST `/reservations/{reservationId}/release` :28 · PATCH `/skus/{sku}/adjust` :34 · POST `/import` :40

## orderService — `OrderController`
- POST `/api/v1/orders/checkout` (U+I) :17 · GET `/api/v1/orders` (U) :24 · GET `/api/v1/orders/{orderId}` (U) :29
- POST `/api/v1/orders/{orderId}/cancel` (U) :35 · POST `/{orderId}/confirm-received` (U) :42 · GET `/{orderId}/timeline` (U) :49
- Admin: GET `/api/v1/admin/orders` :55 · PATCH `/api/v1/admin/orders/{orderId}/status` :60 · POST `/api/v1/admin/orders/{orderId}/manual-refund` :66
- Internal: GET `/internal/v1/orders/{orderId}/snapshot` :72 · PATCH `/internal/v1/orders/{orderId}/payment-status` :77 · PATCH `/internal/v1/orders/{orderId}/shipping-status` :83

## paymentService — `PaymentController`
- POST `/api/v1/payments/intents` (I) :14 · POST `/api/v1/payments/intents/{paymentIntentId}/confirm` :20 · GET `/api/v1/payments/{paymentId}` :25
- Internal: POST `/internal/v1/payments/orders/{orderId}/create` (I) :30 · `/capture` (I) :37 · `/cancel` :44 · `/refund` (I) :49 · POST `/internal/v1/payments/webhooks/{provider}` :56

## shippingService — `ShippingController`
- GET `/api/v1/shipping/fee-estimate` :17 · GET `/api/v1/shipping/providers` :24 · GET `/api/v1/shipping/tracking/{trackingCode}` :29
- Internal: POST `/internal/v1/shipping/orders/{orderId}/create-shipment` :34 · POST `.../cancel-shipment` :40 · GET `.../status` :45 · POST `/internal/v1/shipping/webhooks/{provider}` :50

## userService — `UserController`
- Auth: POST `/api/v1/auth/register` :17 · `/login` :23 · `/refresh-token` :28 · `/logout` :33 · `/forgot-password` :39 · `/reset-password` :44 · `/verify-otp` :50
- Me (U): GET `/api/v1/users/me` :56 · PUT :61 · PATCH `/me/avatar` :67 · PATCH `/me/password` :73 · GET `/me/addresses` :80 · POST :85 · PUT `/me/addresses/{addressId}` :92 · DELETE :99
- Admin: GET `/api/v1/admin/users` :106 · GET `/{userId}` :111 · PATCH `/{userId}/status` :116
- Internal: GET `/internal/v1/users/{userId}/summary` :122 · POST `/internal/v1/users/batch-summary` :127

## reviewService — `ReviewController`
- POST `/api/v1/reviews` (U) :17 · PUT `/api/v1/reviews/{reviewId}` (U) :24 · DELETE (U) :31 · GET `/api/v1/products/{productId}/reviews` :38
- POST `/api/v1/reviews/{reviewId}/vote-helpful` :43 · POST `/{reviewId}/report` :48
- Admin: GET `/api/v1/admin/reviews` :53 · PATCH `/{reviewId}/approve` :58 · PATCH `/{reviewId}/reject` :63
- Internal: GET `/internal/v1/reviews/products/{productId}/rating-summary` :68 · POST `/internal/v1/reviews/verify-purchase` :73

## searchService — `SearchController`
- GET `/api/v1/search/products` :14 · `/suggest` :19 · `/trending-keywords` :24 · `/filter-metadata` :29
- Internal: POST `/internal/v1/search/index/products` :34 · DELETE `/internal/v1/search/index/products/{productId}` :39 · POST `/internal/v1/search/reindex/full` :44

## notificationService — `NotificationController`
- Internal: POST `/internal/v1/notifications/send-email` :16 · `/send-sms` :21 · `/send-push` :26 · `/templates/render` :31 · GET `/internal/v1/notifications/{messageId}/status` :36
- Admin: POST `/api/v1/admin/notification-templates` :41 · PUT `/{templateId}` :46 · GET :52

## analyticsService — `AnalyticsController`
- Internal: POST `/internal/v1/analytics/events` :14 · `/orders/snapshot` :19 · `/products/snapshot` :24
- Admin: GET `/api/v1/admin/analytics/kpi-overview` :29 · `/revenue` :34 · `/top-products` :39 · `/conversion-funnel` :44 · `/search-keywords` :49
