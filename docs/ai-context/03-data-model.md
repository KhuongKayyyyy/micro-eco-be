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
| cart | Cart (+ inner CartItem) | `cart` | user cart or guest cart (cartToken); has lock flag for checkout; items store price/name/thumbnail/sku copied from the productService snapshot (never from the client) and a `selected` flag. `availableQuantity` / `inStock` are NOT stored: they are computed from inventory on every read (response only) |
| inventory | Inventory | `inventory` | per SKU stock |
| inventory | InventoryReservation | `inventory_reservation` | `ReservationStatus`: PENDING, CONFIRMED, RELEASED, EXPIRED |
| order | OrderRecord (+ OrderItemRecord, OrderTimelineEvent embedded) | `orders` | unique lookup `findByIdempotencyKey`; `reservationId` = inventory reservation held for the order; items store sku/productName/unitPrice from the productService snapshot plus `thumbnail` and `variantLabel`. Order-level new fields: `note`, `shippingProvider` (GHN/GHTK/VNP), `trackingCode`, `createdAt`, `updatedAt` (list is sorted by `createdAt` desc; legacy orders may have null new fields) |
| payment | PaymentIntentRecord | `paymentIntents` | single `idempotencyKey` |
| payment | PaymentRecord | `payments` | `idempotencyKeys` list, `gatewayReference`, `transactionId` |
| shipping | ShipmentRecord (+ ShipmentEvent embedded) | `shipments` | trackingCode `TRK-<uuid>` |
| user | User (+ Address embedded) | `users` | `role` USER (default) / ADMIN (set manually in Mongo); `password` is a BCrypt hash (legacy plain passwords are re-hashed on next login). Address = `{id, recipientName, phone, line1, ward, district, city, defaultAddress, type}`; `type` is the enum `AddressType` HOME (default, also for legacy addresses without the field) / OFFICE / OTHER |
| user | RefreshTokenRecord | `refresh_tokens` | id = jti, userId, revoked, expiresAt (TTL index); rotated on refresh, revoked on logout, ALL revoked on password change |
| review | ReviewRecord (+ ReviewReport embedded) | `reviews` | new fields: `authorName` (user fullName at creation, "Customer" for legacy docs), `helpfulVoterIds` (one helpful vote per user), `reports` = list of `ReviewReport{userId, reason, text, createdAt}` (one per user; `reportCount` is a stored counter incremented per new report). Indexes on productId/userId are NOT unique: the one-review-per-user rule is an `existsByProductIdAndUserId` check |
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
| ReviewStatus | PENDING, APPROVED, REJECTED, REPORTED | reviewService/entity (new reviews are created APPROVED; REPORTED = hidden after enough reports) |
| ReportReason | SPAM, OFFENSIVE, INCORRECT, OTHER | reviewService/entity/ReportReason.java |
| AddressType | HOME, OFFICE, OTHER | userService/entity/AddressType.java |
| shipping provider code | GHN, GHTK, VNP (service level STANDARD, ECONOMY, EXPRESS) | orderService (stored as string `shippingProvider`), shippingService |
| UserStatus | ACTIVE, INACTIVE, BLOCKED | userService/entity |
| NotificationChannel / Status | EMAIL, SMS, PUSH / SENT, FAILED, DELIVERED, READ | notificationService/entity |

Status strings from requests are parsed with `Enum.valueOf(x.toUpperCase())` -> invalid value = IllegalArgumentException (500/400 via GlobalExceptionHandler).

## Error envelope (shared `ApiError`)
`{code, message, status, details?, fieldErrors?}` inside `ApiResponse.error`; `details` (List) and `fieldErrors` are omitted when null (`@JsonInclude(NON_NULL)`).
`details` is filled by `InsufficientResourceException(message, details)` (409 `INSUFFICIENT_RESOURCE`, items `{sku, requested, available}`); `fieldErrors` by bean validation (400 `VALIDATION_ERROR`).
`ConflictException(code, message)` carries a custom code (`INVALID_ORDER_STATE`, `CART_LOCKED`).

## DTO shapes added on 2026-12-18 (not entities)
- Cart item response: + `availableQuantity`, `inStock` (live from inventory). Cart response: `{cartId, userId, items, totalItems, subtotal, voucherCode, voucherDiscount, total, selectedAddressId, locked}`.
- Order summary (`GET /orders`): `{id, status, total, paymentStatus, shippingStatus, createdAt, itemCount, firstItem{productId, sku, productName, thumbnail}}`; paged wrapper `{content, page, size, totalElements, totalPages}`.
- Review response: `{id, productId, userId, authorName, rating, title, content, images, helpfulCount, reportCount, status, verifiedPurchase, createdAt, updatedAt}`; paged wrapper `{items, page, size, totalElements, totalPages, hasNext}`.
- Product snapshot: + `configName`, `color`, `warrantyMonths`. Search document (indexed by productService): `productId, name, brandId/Name, categoryId/Name, description (<= 500 chars), price, thumbnail, keywords (configName + SKU colours)`.
