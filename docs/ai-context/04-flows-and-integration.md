# 04 — Flows & inter-service integration (as implemented)

## Topology
Clients call the **api-gateway** (port 8000). It validates the JWT, routes `/api/v1/**` (and the catalog paths `/brand`,
`/product-categories`, `/articles`) to the services, and never routes `/internal/**` (404). Services talk to each other directly
over HTTP with OpenFeign + Resilience4j. No Kafka/RabbitMQ, no service discovery, no RestTemplate/WebClient.

| Caller | Callee | Feign client | Purpose | On failure |
|---|---|---|---|---|
| cartService | productService | `ProductClient` | `GET /internal/v1/products/skus/{sku}` and `/{productId}/snapshot` for price, name, thumbnail | 404 -> `NotFoundException`; else `ExternalServiceException` (never a guessed price) |
| orderService | productService | `ProductClient` | SKU snapshot (salePrice, name) at checkout | same as cart |
| orderService | inventoryService | `InventoryClient` | `POST /internal/v1/inventory/reservations`, `/{id}/confirm`, `/{id}/release` | `ExternalServiceException` |
| orderService | paymentService | `PaymentClient` | `POST /api/v1/payments/intents` (declared, not invoked by checkout) | fallback |
| productService | inventoryService | `InventoryClient` | `POST /internal/v1/inventory/skus/batch` (stock per SKU) | null stock + warning |
| productService | reviewService | `ReviewClient` | `GET /internal/v1/reviews/products/{id}/rating-summary` | null/0 rating + warning |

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
1. `POST /api/v1/orders/checkout` with `Idempotency-Key`, body `items[productId, sku, quantity]`, `shippingAddressId`, `paymentMethod`, optional `shippingFee`, `discount`. Client `unitPrice` and `productName` are deprecated and ignored.
2. If an order with the same idempotency key exists it is returned unchanged.
3. Duplicate SKUs are rejected (`ValidationException`). Each SKU is resolved through productService; subtotal = sum(`salePrice` x quantity); shippingFee default 30000; total = subtotal + shippingFee - discount.
4. Stock is reserved via inventory. If the result is not `SUCCESS` the reservation is released and `InsufficientResourceException` (409) lists the failing SKUs; no order is saved. The reservation is also released if saving fails.
5. The order is saved as PENDING_PAYMENT / payment PENDING / shipping NOT_CREATED with `reservationId` and timeline "Checkout created".
6. Cancel (`POST /api/v1/orders/{id}/cancel`, or admin status CANCELED) releases the reservation (skipped when already PAID). `PATCH /internal/v1/orders/{id}/payment-status` PAID confirms the reservation the first time the order becomes PAID.
No cart lock and no payment intent is triggered automatically.

## Cart pricing (cartService)
Add/update item resolves the SKU snapshot and stores price, name, thumbnail and SKU on the item. If only `productId` is sent, the product's first SKU is used (`/internal/v1/products/{productId}/snapshot`). A SKU not belonging to the product -> `ValidationException`; unknown SKU -> 404. Guest merge matches productId + sku.

## Product detail (productService `getDetailById`, `GET /api/v1/products/{id}/detail`)
One batch call to inventory gives stock per SKU; `stockQuantity` is their sum and each variant has its own `stockQuantity`. Rating (`averageRating`, `totalReviews`) comes from reviewService. If a dependency is down the values are null/0 and a warning is logged; the page never fails.

## Status propagation (manual / internal calls)
- `PATCH /internal/v1/orders/{id}/payment-status`: PAID while PENDING_PAYMENT -> order PAID.
- `PATCH /internal/v1/orders/{id}/shipping-status`: PACKING/SHIPPING/DELIVERED mirrored to OrderStatus.
- cancel -> CANCELED; confirm-received -> DELIVERED; manual-refund -> REFUNDED.

## Intended end-to-end (target, from docs/13) — pieces available
browse (product/search) -> cart -> order checkout (price snapshot + inventory reserve) -> payment
(`intents` -> `confirm` -> internal capture / webhook) -> shipping (`create-shipment`, webhook) -> notification -> analytics.
Not wired yet: payment intent creation from checkout, cart lock/clear after checkout, shipment creation, notification and analytics callbacks.

## Payment (paymentService `PaymentService`)
- createIntent: idempotent by `Idempotency-Key`, status REQUIRES_CONFIRMATION.
- confirm intent: intent CONFIRMED, creates PaymentRecord AUTHORIZED with fake `GATEWAY-<uuid>`.
- internal create/capture/cancel/refund by orderId; webhook sets status by `gatewayReference`. The gateway is simulated.

## Inventory reservation (`InventoryServiceImpl`)
reserve (`@Transactional`): per item PENDING reservation, response SUCCESS / PARTIAL_FAILURE (successful lines stay reserved, so callers release on any non-SUCCESS); confirm PENDING->CONFIRMED; release PENDING->RELEASED. `@Transactional` on Mongo needs a replica set to be effective.

## Cross-cutting (shared)
Every service: `CorrelationIdFilter` (MDC `correlationId`), `GlobalExceptionHandler` -> `ApiResponse.error(ApiError)`; OpenAPI bean with `bearerAuth` scheme and servers (gateway + own port);
Zipkin tracing to `http://localhost:9411/api/v2/spans`, sampling 1.0; actuator `health,info,metrics`.
