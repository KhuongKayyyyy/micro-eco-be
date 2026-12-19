# 06 — Known issues & docs-vs-code drift

## FIXED
- 1. API gateway: `api-gateway` (port 8000) routes, validates JWT, blocks `/internal/**`, CORS, Redis rate limit, aggregated Swagger UI.
- 2. JWT auth: userService issues HS256 access/refresh/guest tokens (refresh rotation in `refresh_tokens`), BCrypt passwords; gateway validates (`JWT_SECRET`, no default).
- 3. Server-side pricing: checkout and cart take prices from productService SKU snapshots and reserve stock in inventoryService; release on cancel, confirm on PAID.
- 6. Product detail uses real per-SKU stock (inventory batch endpoint) and real rating (reviewService), with null/0 fallbacks.
- inventoryService `InsufficientStockException` now maps to 409 (`INSUFFICIENT_STOCK`) and `InventoryNotFoundException` to 404 through the shared handler (both were unhandled 500s).
- Gateway returns 503 JSON (`UpstreamUnavailableHandler`) when an upstream refuses connections or times out, including the aggregated Swagger documents.
- Config: all services have `server.port` 8080..8090 and `${MONGO_URI}` with own database; order payment URL points to 8084; Atlas URI moved to git-ignored `local-secrets.properties`.
- Cart `product.service.url` is now `clients.product.url` and used by `ProductClient`.
- Plan-09 backend gaps (2026-12-18, verified end to end through the gateway, 55/55 checks):
  - Cart: `PUT /items/{id}` accepts `selected` alone; voucher is recomputed server side; `availableQuantity` / `inStock` are real; `merge-from-guest {guestId}`; preview-checkout resolves the shipping address; cart errors map to 4xx (400/404/409) instead of 500.
  - Checkout: 409 `INSUFFICIENT_RESOURCE` carries `details[]`; `note` and `shippingProvider` are accepted and stored; items keep `thumbnail` / `variantLabel`; purchased cart lines are removed after checkout; a COD shipment (trackingCode) is created at checkout.
  - Orders: `paged=true`, `createdAt` / `updatedAt`, `itemCount`, `firstItem`, `trackingCode`; cancel / confirm-received check the state (409 `INVALID_ORDER_STATE`); `GET .../purchased` for reviews.
  - Payment: confirm now moves the order to PAID, confirms the reservation and creates the shipment (paymentService calls the order endpoint with POST; the endpoint accepts PATCH and POST).
  - Shipping: fee-estimate honours provider (GHN/GHTK/VNP), weight and district; providers and tracking endpoints.
  - Catalog/search: `products/search?keyword=`, suggest `price` / `listPrice` / `sku`, compare rules (2-3 ids, same category, ordered, 404), `warrantyMonths` parsed with default 12, `reindex-search` + search batch index and index sync.
  - Reviews: auto-approve, validation rules, duplicate -> 409, server-computed `verifiedPurchase`, `authorName`, paging + filters, once-per-user vote and report, report reasons and hide threshold, rating-summary counts APPROVED only with breakdown.
  - Users: `PUT me` validation, avatar DELETE, password rule + all refresh tokens revoked on change, address `type` + validation + single default rule.
  - Shared/ops: `ApiError.details`, `ConflictException(code, ...)`, file logging with `LOG_DIR`.

## Open issues
- Atlas password still needs rotation (old URI remains in git history if those files were committed).
- inventoryService has Redis config but no Redis usage in code.
- `PaymentClient` (orderService -> paymentService) is declared but never invoked by checkout: no payment intent is created automatically, no cart lock, no notification or analytics call after checkout. (Cart cleanup and COD shipment creation ARE done now.)
- Nothing moves orders to SHIPPING automatically: shipping webhooks and `create-shipment` do not call the order service, so `shipping-status` must be called manually (or by the admin status endpoint).
- `GET /api/v1/cart/preview-checkout` `shippingFee` is still the fixed 30000 mock (fee-estimate is not used there); checkout takes the fee from the request (default 30000).
- No unique Mongo index for one review per user and product: the rule is an `existsByProductIdAndUserId` check, so concurrent requests can create duplicates.
- `POST /internal/v1/products/reindex-search` does not delete stale search documents (products removed while search was down stay indexed).
- The crawled data has no warranty attribute, so `warrantyMonths` in the product detail is always the default 12.
- `reset-password` has no password strength rule (only change-password enforces 8+ chars with a letter and a digit).
- The gateway sets `X-User-Id` only when a valid token is sent, so anonymous callers of the public review list get no own-pending reviews (they see APPROVED only); the app must send the token if it wants its own reviews.
- Payment is recorded as PAID directly on confirm (AUTHORIZED then PAID, simulated gateway, no capture step or real provider).
- No endpoint grants the ADMIN role; set `role=ADMIN` on the user document in Mongo.
- Old random-UUID refresh tokens are invalid after the JWT change (users must log in again).
- `@Transactional` with Mongo requires a replica set + `MongoTransactionManager` (not configured), so inventory reserve/release is not atomic.
- Gateway rate limiter fails open when Redis is down; gateway and inventory health report DOWN without Redis.
- Services trust `X-User-Id`; they must not be exposed without the gateway.
- Catalog writes (POST/PUT/PATCH/DELETE on products, brands, categories, articles) require ADMIN at the gateway; `merge-to-user` and `merge-from-guest` require USER.
- Tests: `UserServiceTest`, `OrderServicePricingTest`, the gateway tests and the inventory error-mapping test are real; other modules only have context-load stubs (fail without Mongo).
- productService Brand/Category/Article endpoints lack the `/api/v1` prefix (inconsistent; the gateway routes `/brand`, `/product-categories`, `/articles` as is).

## Docs drift
- `docs/00-hien-trang...` says payment & inventory services are missing and others are skeletons: outdated; all 11 have APIs.
- `docs/claude/*` says 8 services use ConcurrentHashMap: outdated; all use MongoRepository.
- `docs/claude` roadmap items already done: shared exception hierarchy, ApiResponse/ApiError, GlobalExceptionHandler, CorrelationIdFilter, logback, Zipkin tracing, OpenFeign + Resilience4j, api-gateway, JWT.
- Still missing vs `docs/01`: identity-service (userService does auth), discovery, config server, message broker, Redis usage in services.
