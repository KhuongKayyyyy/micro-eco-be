# 01 — Service map

Root: `C:\Users\knguyen304\Desktop\code\ignore\micro-eco-be`

| Service | Port | Mongo DB | Collections | Main logic file | Extra deps / integrations |
|---|---|---|---|---|---|
| **api-gateway** | 8000 | none | none | `filter/AuthenticationGlobalFilter`, `security/AccessPolicy`, `security/JwtVerifier`, `application.yml` | Reactive Spring Cloud Gateway (does NOT depend on `shared`), Redis rate limiter, jjwt, springdoc webflux (aggregated Swagger UI); routes to all services, blocks `/internal/**` |
| productService | 8080 | `micro-eco` | product, brand, product_category, article | `service/impl/ProductServiceImpl.java` + Brand/Category/Article impls | Feign `InventoryClient` (batch stock), `ReviewClient` (rating summary), `SearchClient` (index sync + reindex) with fallbacks; `mapper/` package |
| cartService | 8081 | `micro-eco-cart` | cart | `service/impl/CartServiceImpl.java` | Feign `ProductClient` (SKU/product snapshot pricing), `InventoryClient` (availableQuantity), `UserClient` (shipping address) |
| inventoryService | 8082 | `micro-eco-inventory` | inventory, inventory_reservation | `service/impl/InventoryServiceImpl.java` | spring-data-redis (dep only, unused in code) |
| orderService | 8083 | `micro-eco-order` | orders | `service/OrderService.java` | Feign `ProductClient`, `InventoryClient`, `PaymentClient`, `CartClient`, `ShippingClient` + Resilience4j |
| paymentService | 8084 | `micro-eco-payment` | paymentIntents, payments | `service/PaymentService.java` | Feign `OrderClient` (payment-status, POST) |
| shippingService | 8085 | `micro-eco-shipping` | shipments | `service/ShippingService.java` | |
| userService | 8086 | `micro-eco-user` | users, refresh_tokens | `service/UserService.java`, `service/JwtService.java` | jjwt (HS256 tokens), spring-security-crypto (BCrypt); `UserServiceTest` |
| reviewService | 8087 | `micro-eco-review` | reviews | `service/ReviewService.java` | Feign `OrderClient` (purchased check), `UserClient` (author name) |
| searchService | 8088 | `micro-eco-search` | search_documents, keyword_hits | `service/SearchService.java` | |
| notificationService | 8089 | `micro-eco-notification` | notification_messages, notification_templates | `service/NotificationService.java` | |
| analyticsService | 8090 | `micro-eco-analytics` | analytics_events, analytics_order_snapshots, analytics_product_snapshots | `service/AnalyticsService.java` | |

All Feign clients use Resilience4j circuit breakers with fallback(factories): cart/order never fall back to guessed prices
(`ExternalServiceException`); the product detail page falls back to null/0 stock and rating with a warning; cart stock/address lookups, order cart-cleanup/shipment calls and review order/user lookups degrade silently (null fields, skipped step, `purchased=false`).
Paths are relative to `<service>/src/main/java/com/example/<service>/`.
## Common dependencies (every service pom)
spring-boot-starter-web, -data-mongodb, -validation, -logging, -actuator, lombok, `shared`,
micrometer-tracing-bridge-brave, zipkin-reporter-brave (orderService lacks zipkin-reporter-brave in pom list).

## shared (library, not runnable)
`shared/src/main/java/com/example/shared/`
- `config/SharedAutoConfiguration` — auto-registered via `META-INF/spring/...AutoConfiguration.imports`; adds
  `CorrelationIdFilter` + `GlobalExceptionHandler` + an OpenAPI bean (`bearerAuth` JWT scheme, servers = `openapi.servers` default gateway `http://localhost:8000` plus the service port) to every web service.
- `dto/ApiResponse<T>`, `ApiError`, `PaginationInfo` — standard envelope.
- `exception/ApplicationException` (abstract, carries HttpStatus) -> NotFound, Validation, Conflict,
  InsufficientResource, ExternalService, Unauthorized, Forbidden.
- `filter/CorrelationIdFilter` — reads/creates correlation id, puts it in MDC `correlationId`.
- `resources/logback-spring.xml` — pattern `date level [appName] [correlationId] logger - msg`; rolling file `${LOG_DIR:logs}/<appName>.log`.

## dataCrawler (Python)
- `dataCrawler/product/main.py` — crawls phone/laptop/tablet data; input brand JSON in `product/input/`, output
  `product/result/*.json` (~5 MB each) to seed productService.
- `dataCrawler/article/main.py` -> `article/result/article_data.json`.

## Infra (docker-compose.yml at root)
mongo:6.0 (27017, volume mongo-data), openzipkin/zipkin (9411), redis:7-alpine (6379).
