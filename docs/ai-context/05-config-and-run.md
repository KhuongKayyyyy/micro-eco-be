# 05 — Config & how to run

## application.properties (per service, `src/main/resources/`)
Every service has (right after `spring.application.name`):
```
server.port=<port>
spring.config.import=optional:file:../local-secrets.properties,optional:file:./local-secrets.properties
spring.data.mongodb.uri=${MONGO_URI:mongodb://localhost:27017}
spring.data.mongodb.database=<db>
```
plus tracing (`management.zipkin...` -> http://localhost:9411/api/v2/spans, sampling 1.0) and actuator `health,info,metrics`.

| Service | Port | Database | Extra |
|---|---|---|---|
| api-gateway | 8000 | none | `application.yml`: routes, CORS, rate limit, JWT, Swagger aggregation (see below) |
| productService | 8080 | micro-eco | `clients.inventory.url`, `clients.review.url`, `clients.search.url=http://localhost:8088`, `search.index.batch-size=50` (reindex page size), Feign circuit breaker defaults |
| cartService | 8081 | micro-eco-cart | `clients.product.url=http://localhost:8080`, `clients.inventory.url=http://localhost:8082`, `clients.user.url=http://localhost:8086`, Feign circuit breaker defaults |
| inventoryService | 8082 | micro-eco-inventory | `spring.data.redis.host=${REDIS_HOST:localhost}`, `port=${REDIS_PORT:6379}` |
| orderService | 8083 | micro-eco-order | `clients.payment.url` (8084), `clients.product.url` (8080), `clients.inventory.url` (8082), `clients.cart.url` (8081), `clients.shipping.url` (8085), Resilience4j (incl. a `paymentService` instance) |
| paymentService | 8084 | micro-eco-payment | `clients.order.url=http://localhost:8083`, Resilience4j circuit breaker defaults, time limiter 3 s |
| shippingService | 8085 | micro-eco-shipping | |
| userService | 8086 | micro-eco-user | `jwt.secret=${JWT_SECRET}`, `jwt.access-ttl-minutes=15`, `jwt.refresh-ttl-days=7`, `jwt.guest-ttl-days=30` |
| reviewService | 8087 | micro-eco-review | `clients.order.url=http://localhost:8083`, `clients.user.url=http://localhost:8086`, `reviews.report-hide-threshold=3` (distinct reporters that hide a review) |
| searchService | 8088 | micro-eco-search | |
| notificationService | 8089 | micro-eco-notification | |
| analyticsService | 8090 | micro-eco-analytics | |

## Secrets
- Root `local-secrets.properties` (git-ignored) holds `MONGO_URI=...` and `JWT_SECRET=...`. It is imported when the working dir is the service folder (`../`) or repo root (`./`). Env vars with the same names also work and win.
- `JWT_SECRET` is REQUIRED and has no default: userService and api-gateway fail to start without it. Use the same value (at least 32 characters) for both.
- If `MONGO_URI` is missing the services fall back to local `mongodb://localhost:27017` (docker-compose mongo). If Atlas fails (TLS error, IP allow-list) run with env `MONGO_URI=mongodb://localhost:27017`.
- `*.properties.bak` files are git-ignored; delete when no longer needed.
- Rotate the Atlas password if the old URI is in git history.

## api-gateway config (`api-gateway/src/main/resources/application.yml`)
| Key / env var | Default | Meaning |
|---|---|---|
| `server.port` | 8000 | gateway port |
| `jwt.secret` = `${JWT_SECRET}` | none (required) | HS256 secret, same as userService |
| `gateway.upstreams.<name>` / `UPSTREAM_<NAME>_URL` | `http://localhost:<port>` | upstream base URL per service (product, cart, inventory, order, payment, shipping, user, review, search, notification, analytics) |
| `GATEWAY_CORS_ORIGIN_PATTERNS` | `http://localhost:*,http://127.0.0.1:*` | allowed CORS origin patterns |
| `gateway.rate-limit.replenish-rate` / `burst-capacity` | 20 / 40 | Redis `RequestRateLimiter` (key = user id or client IP) |
| `REDIS_HOST` / `REDIS_PORT` | localhost / 6379 | Redis for the rate limiter |
| `springdoc.swagger-ui.urls` | 11 entries | aggregated Swagger UI, each pointing to `/v3/api-docs/<service>` |
Shared OpenAPI property (all services): `openapi.servers` (default `http://localhost:8000`), the service's own `http://localhost:<port>` is always appended.

## Logging (shared `logback-spring.xml`)
Console pattern `date level [appName] [correlationId] logger - msg`. Every service also writes a rolling file `${LOG_DIR:logs}/<appName>.log` (relative to the working dir by default): new file daily or at 10 MB, archives under `logs/archive`, 14 days of history, 500 MB total cap. `LOG_DIR` is read from the environment or `local-secrets.properties`. Log files are runtime output (do not commit them).

## Run locally
1. `docker compose up -d` at repo root (mongo 27017, redis 6379, zipkin 9411). Mongo is not needed if you use Atlas. Redis is optional: without it the gateway rate limiter fails open and gateway/inventory `/actuator/health` report DOWN, but requests are still served.
2. `cd shared && mvn clean install` (all services depend on it; after changing it run `mvn -pl . -DskipTests install`).
3. Start order: redis + mongo, `shared` install, product, inventory, review, cart, order, user (then payment, shipping, search, notification, analytics as needed), api-gateway. Each: `cd <service> && mvn spring-boot:run`. For the full checkout/payment/review flows also start shipping, payment and search; after importing products run `POST http://localhost:8080/internal/v1/products/reindex-search` once to fill the search index.
4. Call the API through `http://localhost:8000/api/v1/...` (login at `/api/v1/auth/login`, send `Authorization: Bearer <accessToken>`).
5. Zipkin UI http://localhost:9411 · health `GET http://localhost:<port>/actuator/health`.

## Swagger / OpenAPI
- Aggregated: `http://localhost:8000/swagger-ui.html` (service drop-down; click Authorize and paste the access token; requests go through the gateway). Documents: `http://localhost:8000/v3/api-docs/<service>`.
- Per service: `http://localhost:<port>/swagger-ui.html` and `/v3/api-docs` (springdoc 2.8.13 via `shared`; the gateway uses `springdoc-openapi-starter-webflux-ui` 2.8.13).

## api-gateway in IntelliJ
Open the repo root, import `api-gateway/pom.xml` as a Maven project, create a Spring Boot run configuration for `ApiGatewayApplication` with working directory `api-gateway` (so `../local-secrets.properties` is found), or set env `JWT_SECRET`. Or run `cd api-gateway && mvn spring-boot:run`. Tests: `mvn test`.
Admin role: no endpoint grants it; set `role: "ADMIN"` on the user document in Mongo, then log in again.
