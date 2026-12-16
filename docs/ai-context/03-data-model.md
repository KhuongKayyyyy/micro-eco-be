# 03 — Data model (Mongo collections & enums)

| Service | Entity (`entity/`) | `@Document(collection=)` | Notes |
|---|---|---|---|
| product | Product | `product` | inner `ProductAttribute`, `ProductVariant`, enum `ProductStatus`; compound indexes `category_brand_idx`, `attributes_idx` |
| product | Brand / ProductCategory / Article | `brand` / `product_category` / `article` | category has parent (tree) |
| cart | Cart (+ inner CartItem) | `cart` | user cart or guest cart (cartToken); has lock flag for checkout |
| inventory | Inventory | `inventory` | per SKU stock |
| inventory | InventoryReservation | `inventory_reservation` | `ReservationStatus`: PENDING, CONFIRMED, RELEASED, EXPIRED |
| order | OrderRecord (+ OrderItemRecord, OrderTimelineEvent embedded) | `orders` | unique lookup `findByIdempotencyKey` |
| payment | PaymentIntentRecord | `paymentIntents` | single `idempotencyKey` |
| payment | PaymentRecord | `payments` | `idempotencyKeys` list, `gatewayReference`, `transactionId` |
| shipping | ShipmentRecord (+ ShipmentEvent embedded) | `shipments` | trackingCode `TRK-<uuid>` |
| user | User (+ Address embedded) | `users` | |
| review | ReviewRecord | `reviews` | |
| search | SearchDocument / KeywordHit | `search_documents` / `keyword_hits` | |
| notification | NotificationMessage / NotificationTemplate | `notification_messages` / `notification_templates` | |
| analytics | AnalyticsEvent / OrderSnapshot / ProductSnapshot | `analytics_events` / `analytics_order_snapshots` / `analytics_product_snapshots` | |

## Enums (status values)
| Enum | Values | File |
|---|---|---|
| OrderStatus | PENDING_PAYMENT, PAID, PACKING, SHIPPING, DELIVERED, CANCELED, REFUND_PENDING, REFUNDED | orderService/entity/OrderStatus.java |
| order PaymentStatus | PENDING, AUTHORIZED, PAID, FAILED, REFUNDED | orderService/entity/PaymentStatus.java |
| order ShippingStatus | NOT_CREATED, CREATED, PACKING, SHIPPING, DELIVERED, CANCELED | orderService/entity/ShippingStatus.java |
| payment PaymentStatus | PENDING, AUTHORIZED, PAID, CANCELED, REFUNDED, FAILED | paymentService/entity/PaymentStatus.java (has CANCELED; order's copy does not) |
| PaymentIntentStatus | REQUIRES_CONFIRMATION, CONFIRMED, CANCELED | paymentService/entity |
| ShipmentStatus | CREATED, PACKING, SHIPPING, DELIVERED, CANCELED | shippingService/entity |
| ReviewStatus | PENDING, APPROVED, REJECTED, REPORTED | reviewService/entity |
| UserStatus | ACTIVE, INACTIVE, BLOCKED | userService/entity |
| NotificationChannel / Status | EMAIL, SMS, PUSH / SENT, FAILED, DELIVERED, READ | notificationService/entity |

Status strings from requests are parsed with `Enum.valueOf(x.toUpperCase())` -> invalid value = IllegalArgumentException (500/400 via GlobalExceptionHandler).
