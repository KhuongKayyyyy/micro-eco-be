# 06 — Known issues & docs-vs-code drift (2026-12-16)

## FIXED 2026-12-16 (config)
- ~~1. 8 services had no `server.port`~~ -> ports 8080..8090 assigned (see `05`).
- ~~2. orderService payment URL pointed to 8082 (inventory)~~ -> `clients.payment.url` and `PaymentClient` default now 8084.
- ~~3. 8 services had no Mongo config~~ -> each has `${MONGO_URI}` + own database `micro-eco-<name>`.
- ~~4. YAML `logging:` block in productService properties~~ -> `logging.level.org.springframework.web=DEBUG`.
- ~~5. Atlas URI hard-coded~~ -> moved to git-ignored `local-secrets.properties`. STILL TODO: rotate Atlas password
  (old URI remains in git history if those files were committed).
- 6. inventoryService Redis: host/port config added, but still no Redis usage in code.

## DONE (enhancements)
- #1 API gateway (`api-gateway`, port 8000), #2 JWT auth (userService + gateway validation), #3 server-side pricing + inventory reservation at checkout,
  #6 real stock/rating on product detail. Open items 7, 9, 10 below are resolved by these (cart now uses `ProductClient`; checkout uses snapshot prices and reserves stock; tokens are JWT with BCrypt passwords).
- Remaining: no ADMIN-granting endpoint; old UUID refresh tokens invalid; rate limiter fails open if Redis is down; `PaymentClient` still not invoked by checkout.

## Open issues (items 7, 9, 10 resolved, see above)
7. cartService has `product.service.url` but no HTTP client uses it.
8. `PaymentClient` declared but never invoked by checkout.
9. Checkout trusts client prices; no inventory reserve, no cart lock.
10. Auth tokens are random UUIDs; no JWT, no password hashing found; services trust `X-User-Id`.
11. `@Transactional` with Mongo requires replica set + `MongoTransactionManager` (not configured).
12. Tests: only `userService/.../UserServiceTest.java`; others are context-load stubs (which will fail without Mongo).
13. productService Brand/Category/Article endpoints lack `/api/v1` prefix (inconsistent).

## Docs drift
- `docs/00-hien-trang...` says payment & inventory services missing and other services are skeletons -> outdated; all 11 have APIs.
- `docs/claude/*` says 8 services use ConcurrentHashMap -> outdated: no ConcurrentHashMap found; all use MongoRepository.
- `docs/claude` roadmap items already done: shared exception hierarchy, ApiResponse/ApiError, GlobalExceptionHandler,
  CorrelationIdFilter, logback, Zipkin tracing, OpenFeign + Resilience4j (order->payment).
- Still missing vs `docs/01`: api-gateway, identity-service, discovery, config server, message broker, Redis usage.
