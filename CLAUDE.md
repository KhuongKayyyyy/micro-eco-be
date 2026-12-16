# micro-eco-be — Agent instructions

Java 17 / Spring Boot 3.5 e-commerce backend: 11 independent Maven services + `shared` library + Python `dataCrawler`.
All services persist to MongoDB. No root aggregator pom.

## Read first
1. `docs/ai-context/START-HERE.md` — KB index (built from actual code, 2026-12-16).
2. Then only the file you need: `01-service-map` (ports/DB/collections), `02-endpoints` (Controller:line),
   `03-data-model` (entities/enums), `04-flows-and-integration`, `05-config-and-run`, `06-known-issues`.
3. `docs/00..17` = target design; `docs/claude/*` = improvement plan. Both are partly OUTDATED vs code —
   trust code + `docs/ai-context`, and verify in code before changing anything.

## Layout & conventions
- `<service>/src/main/java/com/example/<service>/{controller,service[/impl],repository,entity,dto,exception}`.
- Business logic lives in `service/*Service(Impl).java`; most request/response DTOs are `public static` inner classes there
  (product/cart/inventory use a `dto/` package).
- Lombok `@Builder/@Data`; IDs = `UUID.randomUUID().toString()`; repositories extend `MongoRepository`.
- Paths: public `/api/v1/...`, admin `/api/v1/admin/...`, service-to-service `/internal/v1/...`.
- User identity comes from header `X-User-Id` (no auth enforcement yet). Sensitive writes need `Idempotency-Key`.
- Errors: throw `com.example.shared.exception.*` (NotFound/Validation/Conflict/...), not `ResponseStatusException`;
  `GlobalExceptionHandler` wraps them in `ApiResponse.error(ApiError)`. `CorrelationIdFilter` puts `correlationId` in MDC.
- Inter-service HTTP: OpenFeign + Resilience4j (pattern: `orderService/client/PaymentClient` + fallback).

## Build & run
- `docker compose up -d` (mongo 27017, redis 6379, zipkin 9411).
- `cd shared && mvn clean install` first, then `cd <service> && mvn spring-boot:run` / `mvn test`.
- Ports: product 8080, cart 8081, inventory 8082, order 8083, payment 8084, shipping 8085, user 8086, review 8087, search 8088, notification 8089, analytics 8090.
- Mongo URI comes from `${MONGO_URI}` (env var or git-ignored root `local-secrets.properties`), fallback local 27017.

## Rules
- **Never write Vietnamese in source code** (comments, Swagger/OpenAPI texts, log/exception messages, identifiers). Use English.
  Only exception: string literals that must match external data exactly (cellphones page labels, product attribute names stored in Mongo).
- Never commit or print secrets. Never write the Atlas URI into `application.properties`; never commit `local-secrets.properties`.
- Keep changes scoped to the service asked; changing `shared` affects all 11 services — rebuild/install it.
- `.properties` files must use `key=value` syntax (no YAML blocks).
- After changing endpoints/entities/config, update the matching file in `docs/ai-context/`.
