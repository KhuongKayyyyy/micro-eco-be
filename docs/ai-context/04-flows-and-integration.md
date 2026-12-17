# 04 — Flows & inter-service integration (as implemented)

## UPDATE (supersedes parts below)
- **Checkout**: `createCheckout` ignores client prices; each SKU is resolved via productService `GET /internal/v1/products/skus/{sku}` (salePrice, name),
  duplicate SKUs are rejected, stock is reserved via inventory `POST /internal/v1/inventory/reservations`; non-SUCCESS -> reservation released and
  `InsufficientResourceException` (failing SKUs listed), order not saved. `reservationId` is stored on the order. Cancel -> release; payment PAID -> confirm.
  Product/inventory down -> `ExternalServiceException`. Idempotency-Key behaviour is unchanged.
- **Cart**: add/update item resolves the SKU snapshot (productId-only requests use `/internal/v1/products/{id}/snapshot`); unknown SKU -> 404.
- **Product detail**: stock per SKU from inventory batch endpoint, rating from review `rating-summary`; on failure null/0 + warning, page never fails.
- **Auth**: userService issues HS256 JWTs (access 15 min, refresh 7 days with rotation stored in `refresh_tokens`, guest 30 days, secret `JWT_SECRET`).
  Gateway validates the token and sets `X-User-Id`/`X-User-Role`; services keep trusting `X-User-Id`. Gateway adds `X-Correlation-ID`, CORS, Redis rate limit.

## Reality check (historical)
Services are mostly **isolated**: the only declared HTTP client in code is
`orderService/client/PaymentClient` (Feign, `POST /api/v1/payments/intents`, url `${clients.payment.url:http://localhost:8082}`,
fallback `PaymentClientFallback`, Resilience4j CB `paymentService`: window 10, failure 50%, open 10s, half-open 3, timeout 3s).
`OrderService.createCheckout` does NOT call it yet (checked lines 142-180). No Kafka/RabbitMQ, no gateway, no discovery,
no RestTemplate/WebClient. The `/internal/v1/...` endpoints exist but are expected to be called by a future orchestrator/the client.

## Checkout (orderService `OrderService.checkout`, line 37)
1. `POST /api/v1/orders/checkout` with `X-User-Id`, `Idempotency-Key`, body CheckoutRequest(items[productId, sku, productName, quantity, unitPrice], shippingFee?, discount?, shippingAddressId, paymentMethod).
2. If an order with same idempotencyKey exists -> return it (idempotent).
3. Else `createCheckout` (line 142): subtotal = sum(unitPrice*qty) — **prices trusted from client**; shippingFee default 30000; total = subtotal + shippingFee - discount.
4. Saves OrderRecord status PENDING_PAYMENT / payment PENDING / shipping NOT_CREATED, timeline "Checkout created".
No cart lock, no inventory reservation, no payment intent is triggered automatically.

## Status propagation (manual / internal calls)
- `PATCH /internal/v1/orders/{id}/payment-status` (line 114): PAID while PENDING_PAYMENT -> order PAID.
- `PATCH /internal/v1/orders/{id}/shipping-status` (line 126): PACKING/SHIPPING/DELIVERED -> mirrored to OrderStatus.
- cancel (line ~56) -> CANCELED; confirm-received -> DELIVERED; manual-refund (line ~101) -> REFUNDED.

## Intended end-to-end (target, from docs/13) — pieces available
browse (product/search) -> cart (`/internal/v1/cart/{u}/lock-for-checkout`, `/snapshot`) -> inventory reserve
(`/internal/v1/inventory/reservations` -> confirm/release) -> order checkout -> payment
(`intents` -> `confirm` -> internal capture / webhook) -> shipping (`create-shipment`, webhook) -> notification -> analytics.

## Payment (paymentService `PaymentService`)
- createIntent (line 35): idempotent by `Idempotency-Key`, status REQUIRES_CONFIRMATION.
- confirm intent (line ~41): intent CONFIRMED, creates PaymentRecord AUTHORIZED with fake `GATEWAY-<uuid>`.
- internal create/capture/cancel/refund by orderId; webhook sets status by `gatewayReference`. Gateway is simulated.

## Inventory reservation (`InventoryServiceImpl`)
reserve (line 43, `@Transactional`): per item, PENDING reservation, response SUCCESS / PARTIAL_FAILURE;
confirm (line 103) PENDING->CONFIRMED; release (line 126) PENDING->RELEASED. `@Transactional` on Mongo needs a replica set to be effective.

## Auth (userService)
Login/register return `UUID` access/refresh tokens (no JWT, no PasswordEncoder found in code). Other services do not
validate tokens; they trust `X-User-Id`.

## Cross-cutting (shared)
Every service: `CorrelationIdFilter` (MDC `correlationId`), `GlobalExceptionHandler` -> `ApiResponse.error(ApiError)`;
Zipkin tracing to `http://localhost:9411/api/v2/spans`, sampling 1.0; actuator `health,info,metrics`.
