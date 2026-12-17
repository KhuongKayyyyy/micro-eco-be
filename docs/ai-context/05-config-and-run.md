# 05 — Config & how to run

## application.properties (per service, `src/main/resources/`) — updated 2026-12-16
Every service now has (right after `spring.application.name`):
```
server.port=<port>
spring.config.import=optional:file:../local-secrets.properties,optional:file:./local-secrets.properties
spring.data.mongodb.uri=${MONGO_URI:mongodb://localhost:27017}
spring.data.mongodb.database=<db>
```
plus tracing (`management.zipkin...` -> http://localhost:9411/api/v2/spans, sampling 1.0) and actuator `health,info,metrics`.

| Service | Port | Database | Extra |
|---|---|---|---|
| productService | 8080 | micro-eco | `logging.level.org.springframework.web=DEBUG` |
| cartService | 8081 | micro-eco-cart | `product.service.url=http://localhost:8080` |
| inventoryService | 8082 | micro-eco-inventory | `spring.data.redis.host=${REDIS_HOST:localhost}`, `port=${REDIS_PORT:6379}` |
| orderService | 8083 | micro-eco-order | `clients.payment.url=http://localhost:8084`, openfeign CB + resilience4j `paymentService` |
| paymentService | 8084 | micro-eco-payment | |
| shippingService | 8085 | micro-eco-shipping | |
| userService | 8086 | micro-eco-user | |
| reviewService | 8087 | micro-eco-review | |
| searchService | 8088 | micro-eco-search | |
| notificationService | 8089 | micro-eco-notification | |
| analyticsService | 8090 | micro-eco-analytics | |

## Secrets
- Mongo Atlas URI lives ONLY in root `local-secrets.properties` (`MONGO_URI=...`), git-ignored.
- Imported when the working dir is the service folder (`../`) or repo root (`./`). Env var `MONGO_URI` also works and wins.
- If neither is found -> falls back to local `mongodb://localhost:27017` (docker-compose mongo).
- `*.properties.bak` (pre-fix backups, still contain the old URI) are git-ignored; delete when no longer needed.

## New config keys (pricing, detail, JWT, gateway)
- `clients.product.url` (cart, order), `clients.inventory.url` (order, product), `clients.review.url` (product); plus
  `spring.cloud.openfeign.circuitbreaker.enabled=true`, `resilience4j.circuitbreaker.configs.default.*`, `resilience4j.timelimiter.configs.default.timeout-duration`.
- userService: `jwt.secret=${JWT_SECRET}` (required, no default, at least 32 bytes; put `JWT_SECRET=...` in the git-ignored root `local-secrets.properties` or an env var, otherwise startup fails), `jwt.access-ttl-minutes=15`, `jwt.refresh-ttl-days=7`, `jwt.guest-ttl-days=30`.
- api-gateway (`api-gateway/src/main/resources/application.yml`, port 8000): `jwt.secret=${JWT_SECRET}` (required, must equal userService),
  `GATEWAY_CORS_ORIGIN_PATTERNS`, `UPSTREAM_<NAME>_URL` env overrides (`gateway.upstreams.*`), `gateway.rate-limit.*` (replenish 20 / burst 40),
  `REDIS_HOST`, `REDIS_PORT`. Set the same `JWT_SECRET` env var for userService and api-gateway outside local dev.

## api-gateway (IntelliJ)
Open the repo root, import `api-gateway/pom.xml` as a Maven project, run `ApiGatewayApplication` (set env `JWT_SECRET` if not using the dev default).
Or: `cd api-gateway && mvn spring-boot:run`. Requires Redis on 6379. Test: `mvn test`. Call `http://localhost:8000/api/v1/...` instead of service ports.
Admin role: no endpoint grants it; set `role: "ADMIN"` on the user document in Mongo.

## Start order
redis + mongo (`docker compose up -d`) -> `shared` install -> product -> inventory -> review -> cart -> order -> user -> (payment, shipping, search, ...) -> api-gateway.

## Run locally
1. `docker compose up -d` at repo root (mongo 27017, redis 6379, zipkin 9411) — needed for Redis/Zipkin, and Mongo if not using Atlas.
2. `cd shared && mvn clean install` (all services depend on it).
3. `cd <service> && mvn spring-boot:run`.
4. Zipkin UI http://localhost:9411 · health `GET http://localhost:<port>/actuator/health`.
5. Swagger UI `http://localhost:<port>/swagger-ui.html` · OpenAPI JSON `/v3/api-docs` (springdoc 2.8.13, added via `shared` → every service; re-`mvn -pl . install` shared after changing it).
