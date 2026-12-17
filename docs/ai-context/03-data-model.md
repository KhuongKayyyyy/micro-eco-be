# 03 — Data model (Mongo collections & enums)

> SKU model (2026-12-16, `dataCrawler/catalog/migrate_skus.py` applied on Atlas + local):
> - `product` = ONE configuration of a model (e.g. iPhone 17 Pro Max 256GB). Configurations of the same model share
>   `groupKey` (`g-<slug>` from cellphones config links, or `n-<name-without-storage>`); label in `configName`.
> - `product.skus[] {sku, color, price, listPrice, image}` = sellable units (one per colour, or one `-default`).
>   SKU codes derive from the product link slug, are identical on Atlas and local, unique index `skus.sku`.
>   `variants` field was removed (API still returns a legacy `variants` list for micro-eco-ui).
> - Endpoints: `GET /api/v1/products/storage-variants?name=` and `/{id}/configs` (group), `GET /internal/v1/products/skus/{sku}` (price snapshot for cart/order).
> - `micro-eco-inventory.inventory`: one row per SKU (seeded 50 units each with `--seed-stock 50`).
> - After importing new crawl data run `python migrate_skus.py --seed-stock 50` (Atlas) and again with `--uri mongodb://localhost:27017`.

> Catalog structure (`dataCrawler/catalog/migrate_structure.py` applied on Atlas + local):
> - Root categories (parentId null): Phone `…cb61f`, Tablet `…cb627`, Laptop `…cb62e`, Sound `…cb635`, Camera `…cb641`,
>   Smartwatch `…cb63a`, Accessory `…cb651`. All 37 sub-categories now point to these roots.
> - `product`: + `listPrice` (original price before discount, nullable), `link` (unique sparse index, crawler upsert key),
>   `subCategoryIds[]` (collections, many-to-many; search `categoryId` filter matches root OR sub).
>   `variants[]` = `{sku, type CONFIG|COLOR, name, price:int, listPrice, image, link}`. Prices stored as int (VND).
> - `brand`: + `categoryIds[]` (roots the brand sells in); `/brand/by-category/{id}` = brands with products there ∪ tagged brands.
> - Brand names fixed: Xioami→Xiaomi, Mastel→Masstel.
> - New categories are crawled with `dataCrawler/catalog/crawl.py` + `import_mongo.py` (see its README).

| Service | Entity (`entity/`) | `@Document(collection=)` | Notes |
|---|---|---|---|
| product | Product | `product` | inner `ProductAttribute`, `ProductVariant`, enum `ProductStatus`; compound indexes `category_brand_idx`, `attributes_idx` |
| product | Brand / ProductCategory / Article | `brand` / `product_category` / `article` | category has parent (tree) |
| cart | Cart (+ inner CartItem) | `cart` | user cart or guest cart (cartToken); has lock flag for checkout; items store price/name/thumbnail/sku copied from the productService snapshot (never from the client) |
| inventory | Inventory | `inventory` | per SKU stock |
| inventory | InventoryReservation | `inventory_reservation` | `ReservationStatus`: PENDING, CONFIRMED, RELEASED, EXPIRED |
| order | OrderRecord (+ OrderItemRecord, OrderTimelineEvent embedded) | `orders` | unique lookup `findByIdempotencyKey`; `reservationId` = inventory reservation held for the order; items store sku/productName/unitPrice from the productService snapshot |
| payment | PaymentIntentRecord | `paymentIntents` | single `idempotencyKey` |
| payment | PaymentRecord | `payments` | `idempotencyKeys` list, `gatewayReference`, `transactionId` |
| shipping | ShipmentRecord (+ ShipmentEvent embedded) | `shipments` | trackingCode `TRK-<uuid>` |
| user | User (+ Address embedded) | `users` | `role` USER (default) / ADMIN (set manually in Mongo); `password` is a BCrypt hash (legacy plain passwords are re-hashed on next login) |
| user | RefreshTokenRecord | `refresh_tokens` | id = jti, userId, revoked, expiresAt (TTL index); rotated on refresh, revoked on logout |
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
