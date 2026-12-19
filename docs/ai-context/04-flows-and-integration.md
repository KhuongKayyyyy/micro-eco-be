# 04 — Flows & inter-service integration (as implemented)

## Topology
Clients call the **api-gateway** (port 8000). It validates the JWT, routes `/api/v1/**` (and the catalog paths `/brand`,
`/product-categories`, `/articles`) to the services, and never routes `/internal/**` (404). Services talk to each other directly
over HTTP with OpenFeign + Resilience4j. No Kafka/RabbitMQ, no service discovery, no RestTemplate/WebClient.

| Caller | Callee | Feign client | Purpose | On failure |
|---|---|---|---|---|
| cartService | productService | `ProductClient` | `GET /internal/v1/products/skus/{sku}` and `/{productId}/snapshot` for price, name, thumbnail | 404 -> `NotFoundException`; else `ExternalServiceException` (never a guessed price) |
| orderService | productService | `ProductClient` | SKU snapshot (salePrice, name, thumbnail, configName, color) at checkout | same as cart |
| orderService | inventoryService | `InventoryClient` | `POST /internal/v1/inventory/reservations`, `/{id}/confirm`, `/{id}/release` | `ExternalServiceException` |
| orderService | paymentService | `PaymentClient` | `POST /api/v1/payments/intents` (declared, not invoked by checkout) | fallback |
| orderService | cartService | `CartClient` | `POST /internal/v1/cart/{userId}/remove-purchased` after checkout | fallback factory throws `ExternalServiceException`; the caller logs and ignores it |
| orderService | shippingService | `ShippingClient` | `POST /internal/v1/shipping/orders/{orderId}/create-shipment` (COD at checkout, others on PAID); cancel-shipment on cancel | fallback factory throws `ExternalServiceException`; callers ignore it for creation (order stays without trackingCode) |
| cartService | inventoryService | `InventoryClient` | `POST /internal/v1/inventory/skus/batch` for `availableQuantity` / `inStock` | fallback returns null -> fields null, cart still served |
| cartService | userService | `UserClient` | `GET /api/v1/users/me/addresses` (with `X-User-Id`) to build `shippingAddress` in preview-checkout | fallback returns an empty list -> only `{addressId}` is shown |
| paymentService | orderService | `OrderClient` | `POST /internal/v1/orders/{id}/payment-status` (POST, not PATCH: the default Feign HTTP client cannot send PATCH) | fallback factory throws `ExternalServiceException` (502) |
| productService | inventoryService | `InventoryClient` | `POST /internal/v1/inventory/skus/batch` (stock per SKU) | null stock + warning |
| productService | reviewService | `ReviewClient` | `GET /internal/v1/reviews/products/{id}/rating-summary` | null/0 rating + warning |
| productService | searchService | `SearchClient` | `POST /internal/v1/search/index/products` (upsert on create/update), `DELETE .../{id}`, `POST .../index/products/batch` (reindex) | fallback returns null; failures are logged and swallowed |
| reviewService | orderService | `OrderClient` | `GET /internal/v1/orders/users/{userId}/purchased?productId=` | fallback returns `purchased=false` |
| reviewService | userService | `UserClient` | `GET /internal/v1/users/{id}/summary` (authorName) | fallback -> author "Customer" |

Base URLs: `clients.<name>.url` in each `application.properties`. Circuit breakers: `spring.cloud.openfeign.circuitbreaker.enabled=true`,
`resilience4j.circuitbreaker.configs.default.*` (window 10, failure 50%, open 10s, 404 ignored), time limiter 2-3 s.

## Authentication (JWT)
1. `POST /api/v1/auth/register` / `login` (userService): passwords are BCrypt (legacy plain passwords are accepted once and re-hashed). Response: `accessToken` (15 min), `refreshToken` (7 days), `role`, `expiresIn`.
2. `POST /api/v1/auth/refresh-token` rotates the refresh token (stored in `refresh_tokens`); reusing a revoked token revokes all tokens of that user. `POST /api/v1/auth/logout` revokes it.
3. `POST /api/v1/auth/guest-token` -> JWT with `sub=GUEST_<uuid>`, role GUEST, 30 days (cart / guest-cart only).
4. Tokens are HS256 with claims `sub` (userId), `role` (USER/ADMIN/GUEST), `type` (access/refresh); secret `JWT_SECRET` must be identical in userService and the gateway.
5. Gateway filter: validates `Authorization: Bearer`, strips client-sent `X-User-Id`/`X-User-Role`, sets them from the token, enforces the access rules in `02-endpoints.md` (401 no/invalid token, 403 wrong role). It also adds `X-Correlation-ID` and rate limits (Redis, keyed by user id or IP; fails open if Redis is down).
6. Services only read `X-User-Id`; they do not validate tokens themselves.

## Checkout (orderService `OrderService.checkout` / `createCheckout`)
1. `POST /api/v1/orders/checkout` with `Idempotency-Key`, body `items[productId, sku, quantity]`, `shippingAddressId`, `paymentMethod`, optional `shippingFee`, `discount`, `note` (<= 500), `shippingProvider` (GHN/GHTK/VNP, default GHN). Client `unitPrice` and `productName` are deprecated and ignored.
2. If an order with the same idempotency key exists it is returned unchanged.
3. Duplicate SKUs are rejected (`ValidationException`), as are a SKU that does not belong to the product and a SKU without price. Each SKU is resolved through productService; subtotal = sum(`salePrice` x quantity); shippingFee default 30000; total = subtotal + shippingFee - discount. Each item keeps `thumbnail` and `variantLabel`.
4. Stock is reserved via inventory. If the result is not `SUCCESS` the reservation is released and `InsufficientResourceException` (409 `INSUFFICIENT_RESOURCE`, `details:[{sku, requested, available}]`) is thrown; no order is saved. The reservation is also released if saving fails.
5. The order is saved as PENDING_PAYMENT / payment PENDING / shipping NOT_CREATED with `reservationId`, `note`, `shippingProvider`, `createdAt`/`updatedAt` and timeline "Checkout created".
6. COD only: a shipment is created right away (`ShippingClient.createShipment`, serviceLevel GHN->STANDARD, GHTK->ECONOMY, VNP->EXPRESS, `codAmount = total`). On success the order gets `trackingCode`, shippingStatus CREATED and a timeline entry "Shipment created". Failure is logged and ignored (the order stays valid without trackingCode).
7. Cart cleanup: `CartClient.removePurchased(userId, skus)` -> `POST /internal/v1/cart/{userId}/remove-purchased` removes the selected lines with the ordered SKUs, clears the voucher and releases the lock. Best effort: failures are logged and ignored, so the client should refresh the cart after checkout but need not delete lines itself.
8. Cancel (`POST /api/v1/orders/{id}/cancel`, only from PENDING_PAYMENT or PAID, else 409 `INVALID_ORDER_STATE`) releases the reservation (skipped when already PAID) and cancels the shipment when a trackingCode exists. `confirm-received` only from SHIPPING (else 409 `INVALID_ORDER_STATE`). No cart lock and no payment intent is triggered automatically.

## Payment confirm flow (paymentService -> orderService)
1. Client creates an intent (`POST /api/v1/payments/intents`, `Idempotency-Key`) -> REQUIRES_CONFIRMATION.
2. `POST /api/v1/payments/intents/{id}/confirm`: intent CONFIRMED; a payment record is created AUTHORIZED and set PAID directly (simulated gateway, `GATEWAY-<uuid>`).
3. `OrderClient.updatePaymentStatus(orderId, "PAID")` -> `POST /internal/v1/orders/{id}/payment-status` (the endpoint accepts PATCH and POST; the Feign client uses POST).
4. orderService: PENDING_PAYMENT -> PAID, payment PAID, inventory reservation CONFIRMED (first time only), shipment created for non-COD orders (best effort), timeline entry. PAID on a CANCELED order -> 409 `INVALID_ORDER_STATE`.
5. Repeat confirm on a CONFIRMED intent returns the same payment and notifies the order again (idempotent). A processing error notifies the order FAILED (quietly) and rethrows; an order-service outage -> 502 and the call is safe to retry; a canceled intent -> 409.

## Guest-cart merge flow
Login/register first, then `POST /api/v1/cart/merge-from-guest {guestId}` with the USER token (the guest id is the `GUEST_<uuid>` from `guest-token`). cartService loads the guest cart by id, merges lines by SKU (productId when no SKU; quantities summed, `selected` = either side), recomputes the voucher, deletes the guest cart and returns the user cart. Calling it again returns the user cart (idempotent); a locked user cart -> 409. The older `/api/v1/guest-cart/merge-to-user` (header `X-Cart-Token`) still works.

## Cart pricing (cartService)
Add/update item resolves the SKU snapshot and stores price, name, thumbnail and SKU on the item. If only `productId` is sent, the product's first SKU is used (`/internal/v1/products/{productId}/snapshot`). A SKU not belonging to the product -> `ValidationException`; unknown SKU -> 404. `PUT` with only `selected` skips the snapshot refresh. Every mutation ends in `recomputeVoucher` (SAVE* 10% of the selected subtotal, WELCOME* 50000, capped). On read each line gets `availableQuantity` / `inStock` from one batch call to inventory (null when inventory is down).

## Search index sync and reindex (productService -> searchService)
- Product create/update calls `POST /internal/v1/search/index/products` (upsert); delete calls `DELETE /internal/v1/search/index/products/{id}`. Failures are logged and swallowed, so the catalog never fails because search is down.
- Full rebuild: `POST /internal/v1/products/reindex-search` pages all products (`search.index.batch-size`, default 50) and pushes each batch to `POST /internal/v1/search/index/products/batch` (`saveAll`, returns `{indexed}`); the result is `{total, indexed, failed}`. Stale documents of deleted products are not removed. `POST /internal/v1/search/reindex/full` in searchService only returns the document count.

## Review verified-purchase flow (reviewService)
`POST /api/v1/reviews` -> reviewService asks orderService `GET /internal/v1/orders/users/{userId}/purchased?productId=`; `verifiedPurchase = purchased` (a DELIVERED order contains the product), false when orderService is down. The author name comes from userService `GET /internal/v1/users/{id}/summary` (fallback "Customer"). The review is stored APPROVED; the client cannot send `verifiedPurchase`. Reports from `reviews.report-hide-threshold` distinct users flip the review to REPORTED (hidden from public lists).

## Product detail (productService `getDetailById`, `GET /api/v1/products/{id}/detail`)
One batch call to inventory gives stock per SKU; `stockQuantity` is their sum and each variant has its own `stockQuantity`. Rating (`averageRating`, `totalReviews`) comes from reviewService. If a dependency is down the values are null/0 and a warning is logged; the page never fails.

## Status propagation (manual / internal calls)
- `PATCH|POST /internal/v1/orders/{id}/payment-status`: PAID while PENDING_PAYMENT -> order PAID (see Payment confirm flow).
- `PATCH /internal/v1/orders/{id}/shipping-status`: PACKING/SHIPPING/DELIVERED mirrored to OrderStatus. Nothing calls it automatically: shipping webhooks do not update the order, so orders never reach SHIPPING on their own.
- cancel -> CANCELED; confirm-received -> DELIVERED; manual-refund -> REFUNDED.

## Intended end-to-end (target, from docs/13) — pieces available
browse (product/search) -> cart -> order checkout (price snapshot + inventory reserve, cart cleanup, COD shipment) -> payment
(`intents` -> `confirm` -> order PAID + shipment) -> shipping (`create-shipment`, webhook) -> notification -> analytics.
Not wired yet: payment intent creation from checkout, cart lock, shipping webhook -> order status, notification and analytics callbacks.

## Payment (paymentService `PaymentService`)
- createIntent: idempotent by `Idempotency-Key`, status REQUIRES_CONFIRMATION.
- confirm intent: see "Payment confirm flow" (PaymentRecord ends PAID, order is notified).
- internal create/capture/cancel/refund by orderId; webhook sets status by `gatewayReference`. The gateway is simulated.

## Inventory reservation (`InventoryServiceImpl`)
reserve (`@Transactional`): per item PENDING reservation, response SUCCESS / PARTIAL_FAILURE (successful lines stay reserved, so callers release on any non-SUCCESS); confirm PENDING->CONFIRMED; release PENDING->RELEASED. `@Transactional` on Mongo needs a replica set to be effective.

## Cross-cutting (shared)
Every service: `CorrelationIdFilter` (MDC `correlationId`), `GlobalExceptionHandler` -> `ApiResponse.error(ApiError)` (`ApiError` has optional `details` and `fieldErrors`); OpenAPI bean with `bearerAuth` scheme and servers (gateway + own port);
file logging via `logback-spring.xml` to `${LOG_DIR:logs}/<appName>.log` (see 05);
Zipkin tracing to `http://localhost:9411/api/v2/spans`, sampling 1.0; actuator `health,info,metrics`.
