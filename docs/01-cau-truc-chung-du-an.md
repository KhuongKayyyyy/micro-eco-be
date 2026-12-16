# Cau truc chung du an microservice e-commerce (Java/Spring Boot)

## Danh sach service de dat muc production
- `api-gateway`
- `identity-service` (authn/authz, token)
- `user-service`
- `product-service`
- `inventory-service` (can them moi)
- `cart-service`
- `order-service`
- `payment-service` (can them moi)
- `shipping-service`
- `review-service`
- `search-service`
- `notification-service`
- `analytics-service`

## Ha tang chung
- **Discovery**: Eureka/Consul.
- **Config**: Spring Cloud Config.
- **Message broker**: Kafka/RabbitMQ.
- **Database per service**: MongoDB hoac RDBMS tuy domain.
- **Redis**: cache, lock, rate-limit counter, idempotency.
- **Observability**: Prometheus + Grafana, ELK/OpenSearch, OpenTelemetry.

## De xuat folder-level
```text
micro-eco-be/
  platform/
    api-gateway/
    config-server/
    service-registry/
  services/
    product-service/
    inventory-service/
    cart-service/
    order-service/
    payment-service/
    shipping-service/
    user-service/
    review-service/
    search-service/
    notification-service/
    analytics-service/
  shared/
    contracts/         # OpenAPI + event schema
    libs-common/       # trace, error model, auth starter
  ops/
    docker/
    k8s/
    monitoring/
  docs/
```

## Nguyen tac API
- Public API qua `api-gateway`: `/api/v1/...`
- Internal API qua private network: `/internal/v1/...`
- Event-driven cho side-effect: stock reserve, payment completed, order status changed.
- Idempotency key cho endpoint nhay cam (`checkout`, `payment`, `refund`).
