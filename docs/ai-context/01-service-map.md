# 01 — Service map

> Config fixed 2026-12-16: ports/DBs below marked "NOT SET" are now 8083..8090 / `micro-eco-<name>` — see `05-config-and-run.md`.

Root: `C:\Users\knguyen304\Desktop\code\ignore\micro-eco-be`

| Service | Port (`server.port`) | Mongo DB (`spring.data.mongodb.database`) | Collections | Main logic file (lines) | Extra deps |
|---|---|---|---|---|---|
| productService | 8080 | `micro-eco` (Atlas) | product, brand, product_category, article | `service/impl/ProductServiceImpl.java` (451) + Brand/Category/Article impls | mapper/ package |
| cartService | 8081 | `micro-eco-cart` (Atlas) | cart | `service/impl/CartServiceImpl.java` (405) | `product.service.url=http://localhost:8080` (property only, no HTTP client found) |
| inventoryService | 8082 | `micro-eco-inventory` (Atlas) | inventory, inventory_reservation | `service/impl/InventoryServiceImpl.java` (204) | spring-data-redis (dep only, unused in code) |
| orderService | NOT SET (-> 8080) | NOT SET (-> localhost:27017/test) | orders | `service/OrderService.java` (380) | OpenFeign `PaymentClient` + Resilience4j |
| paymentService | NOT SET (-> 8080) | NOT SET | paymentIntents, payments | `service/PaymentService.java` (274) | |
| shippingService | NOT SET | NOT SET | shipments | `service/ShippingService.java` (217) | |
| userService | NOT SET | NOT SET | users | `service/UserService.java` (519) | only service with a real unit test (`UserServiceTest`) |
| reviewService | NOT SET | NOT SET | reviews | `service/ReviewService.java` (271) | |
| searchService | NOT SET | NOT SET | search_documents, keyword_hits | `service/SearchService.java` (278) | |
| notificationService | NOT SET | NOT SET | notification_messages, notification_templates | `service/NotificationService.java` (203) | |
| analyticsService | NOT SET | NOT SET | analytics_events, analytics_order_snapshots, analytics_product_snapshots | `service/AnalyticsService.java` (248) | |

| **api-gateway** (new, reactive Spring Cloud Gateway, NOT depending on `shared`) | 8000 | none | none | `filter/AuthenticationGlobalFilter`, `security/AccessPolicy`, `security/JwtVerifier`, `application.yml` | Redis (rate limiter), jjwt; routes to all services, blocks `/internal/**` |

Feign clients added: cartService -> product (`ProductClient`); orderService -> product (`ProductClient`), inventory (`InventoryClient`), payment;
productService -> inventory (`InventoryClient`, batch stock), review (`ReviewClient`, rating summary). All use Resilience4j circuit breakers and fallback(factories).
userService now uses jjwt + spring-security-crypto (BCrypt).

Paths are relative to `<service>/src/main/java/com/example/<service>/`.

## Common dependencies (every service pom)
spring-boot-starter-web, -data-mongodb, -validation, -logging, -actuator, lombok, `shared`,
micrometer-tracing-bridge-brave, zipkin-reporter-brave (orderService lacks zipkin-reporter-brave in pom list).

## shared (library, not runnable)
`shared/src/main/java/com/example/shared/`
- `config/SharedAutoConfiguration` — auto-registered via `META-INF/spring/...AutoConfiguration.imports`; adds
  `CorrelationIdFilter` + `GlobalExceptionHandler` to every web service.
- `dto/ApiResponse<T>`, `ApiError`, `PaginationInfo` — standard envelope.
- `exception/ApplicationException` (abstract, carries HttpStatus) -> NotFound, Validation, Conflict,
  InsufficientResource, ExternalService, Unauthorized, Forbidden.
- `filter/CorrelationIdFilter` — reads/creates correlation id, puts it in MDC `correlationId`.
- `resources/logback-spring.xml` — pattern `date level [appName] [correlationId] logger - msg`.

## dataCrawler (Python)
- `dataCrawler/product/main.py` — crawls phone/laptop/tablet data; input brand JSON in `product/input/`, output
  `product/result/*.json` (~5 MB each) to seed productService.
- `dataCrawler/article/main.py` -> `article/result/article_data.json`.

## Infra (docker-compose.yml at root)
mongo:6.0 (27017, volume mongo-data), openzipkin/zipkin (9411), redis:7-alpine (6379).
