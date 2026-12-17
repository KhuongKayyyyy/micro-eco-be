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

## Open issues
- Atlas password still needs rotation (old URI remains in git history if those files were committed).
- inventoryService has Redis config but no Redis usage in code.
- `PaymentClient` is declared but never invoked by checkout; no payment intent, cart clear/lock, shipment, notification or analytics call after checkout.
- No endpoint grants the ADMIN role; set `role=ADMIN` on the user document in Mongo.
- Old random-UUID refresh tokens are invalid after the JWT change (users must log in again).
- `@Transactional` with Mongo requires a replica set + `MongoTransactionManager` (not configured), so inventory reserve/release is not atomic.
- Gateway rate limiter fails open when Redis is down; gateway and inventory health report DOWN without Redis.
- Services trust `X-User-Id`; they must not be exposed without the gateway.
- Catalog writes (POST/PUT/PATCH/DELETE on products, brands, categories, articles) require ADMIN at the gateway; `merge-to-user` requires USER.
- Tests: `UserServiceTest`, `OrderServicePricingTest`, the gateway tests and the inventory error-mapping test are real; other modules only have context-load stubs (fail without Mongo).
- productService Brand/Category/Article endpoints lack the `/api/v1` prefix (inconsistent; the gateway routes `/brand`, `/product-categories`, `/articles` as is).

## Docs drift
- `docs/00-hien-trang...` says payment & inventory services are missing and others are skeletons: outdated; all 11 have APIs.
- `docs/claude/*` says 8 services use ConcurrentHashMap: outdated; all use MongoRepository.
- `docs/claude` roadmap items already done: shared exception hierarchy, ApiResponse/ApiError, GlobalExceptionHandler, CorrelationIdFilter, logback, Zipkin tracing, OpenFeign + Resilience4j, api-gateway, JWT.
- Still missing vs `docs/01`: identity-service (userService does auth), discovery, config server, message broker, Redis usage in services.
