# 02 — Endpoints (generated from controllers)

Every endpoint as `METHOD path -> Controller.java:line` (line of the `@*Mapping` annotation), grouped per service.
The tables between the `endpoints:start` / `endpoints:end` markers are generated; regenerate them after changing endpoints with
`python docs/ai-context/scripts/gen_endpoints.py` (stdlib only; `--check` only reports drift). Text outside the markers is hand-written and is kept.
Total: 145 endpoints in 11 services. Controller paths are relative to `<service>/src/main/java/com/example/<service>/controller/`.

## Access through the gateway (port 8000)
The `Access` column is derived from `api-gateway/.../security/AccessPolicy.java`:

| Access | Meaning |
|---|---|
| public | No token needed: `/api/v1/auth/**`, GET catalog (`/api/v1/products/**`, `/api/v1/brands/**`, `/brand/**`, `/product-categories/**`, `/articles/**`), GET `/api/v1/search/**`, GET product review lists, Swagger UI and `/v3/api-docs/**` |
| USER or GUEST | `/api/v1/cart/**` and `/api/v1/guest-cart/**` accept a user or guest access token (`merge-to-user` and `merge-from-guest` need USER: a GUEST token gets 403) |
| USER | Valid access token with role USER or ADMIN (every other `/api/v1/**` path) |
| ADMIN | `/api/v1/admin/**` and non-GET writes on catalog paths; token role must be ADMIN |
| blocked (404) | `/internal/**` is never routed by the gateway; call the service port directly (service-to-service only) |

The gateway strips any client `X-User-Id` / `X-User-Role` and sets them from the JWT. A request without a valid token to a
non-public path gets 401, a wrong role gets 403. Upstream ports: product 8080, cart 8081, inventory 8082, order 8083, payment 8084,
shipping 8085, user 8086, review 8087, search 8088, notification 8089, analytics 8090.
Business rules: `POST /api/v1/orders/checkout` ignores any client `unitPrice`/`productName` (prices come from productService SKU snapshots);
auth responses include `role` and `expiresIn`; `POST /api/v1/auth/guest-token` returns `{guestId, accessToken, expiresIn}`;
`POST /internal/v1/inventory/skus/batch` takes `{skus:[..]}` and returns `{items:[{sku, availableQuantity}]}`.

## Swagger / OpenAPI
- Per service: `http://localhost:<port>/swagger-ui.html` and `/v3/api-docs` (springdoc, from `shared`). Servers listed: gateway `http://localhost:8000` (property `openapi.servers`) and the service's own port; security scheme `bearerAuth` (HTTP bearer JWT).
- Aggregated on the gateway: `http://localhost:8000/swagger-ui.html` (drop-down with all 11 services). Each document is proxied from `http://localhost:8000/v3/api-docs/<service>` (product, cart, inventory, order, payment, shipping, user, review, search, notification, analytics); a service that is not running returns an error for its document only.
- Internal endpoints appear in the docs (tag `Internal - ...`) but calls through the gateway still return 404.

## Headers
`X-User-Id` (set by the gateway from the JWT, services trust it), `Idempotency-Key` (checkout, payment intents, internal payment create/capture/refund), `X-Cart-Token` (guest cart).

## Business rules of the current contracts (2026-12-18, verified through the gateway)

**Error envelope.** `ApiResponse.error(ApiError)`; `ApiError` = `{code, message, status, details?, fieldErrors?}` (null fields omitted).
Bean validation failures -> 400 `VALIDATION_ERROR` + `fieldErrors`; unreadable JSON -> 400 `MALFORMED_REQUEST`; stock conflicts -> 409 `INSUFFICIENT_RESOURCE` with
`details:[{sku, requested, available}]` (read `details`, do not parse `message`); order state conflicts -> 409 `INVALID_ORDER_STATE`; locked cart -> 409 `CART_LOCKED`; downstream outage -> 502.

**Cart (`/api/v1/cart`)**
- `PUT /items/{itemId}`: `quantity` and `selected` are both optional but at least one is required (else 400); `quantity < 1` -> 400. Sending only `selected` keeps the quantity and the price snapshot; sending `quantity` refreshes the SKU snapshot (price, name, thumbnail).
- Voucher is recomputed by the server on add/update/remove/clear/apply/merge: `SAVE*` = 10% of the SELECTED subtotal (HALF_UP, 0 decimals), `WELCOME*` = flat 50000, discount capped at the subtotal, `total = max(subtotal - discount, 0)`. `subtotal` counts selected lines only; `totalItems` = number of lines. Blank/unknown code on `apply-voucher` -> 400. Clients must not re-apply or recompute the voucher.
- Item fields `availableQuantity` (live inventory; 0 when the SKU is unknown, null when inventory is down) and `inStock = availableQuantity >= quantity` (null when inventory is down).
- `POST /merge-from-guest` body `{guestId}` (must start with `GUEST_`, else 400), USER token only. Merges the guest cart into the user cart by SKU (quantities summed, `selected` = either side selected), deletes the guest cart and returns the user cart. Idempotent: if the guest cart is gone it returns the user cart. 409 when the user cart is locked. Legacy `/api/v1/guest-cart/merge-to-user` still exists.
- `GET /preview-checkout`: `shippingAddress` = `{addressId, fullName, phone, fullAddress, line1, ward, district, city}` resolved from userService (null when none is selected; only `{addressId}` when the lookup fails). `shippingFee` is still the fixed 30000 mock; `total = max(subtotal - discount, 0) + shippingFee`.
- Internal `POST /internal/v1/cart/{userId}/remove-purchased` body `{skus:[..]}` (204): removes the selected lines with those SKUs, clears the voucher, recomputes and releases the lock; a missing cart is a no-op.

**Orders (`/api/v1/orders`)**
- Checkout body adds `note` (max 500) and `shippingProvider` (GHN, GHTK, VNP; trimmed/uppercased, default GHN, not validated against the list). Duplicate SKUs, a SKU of another product or a SKU without price -> 400. Items store `thumbnail` and `variantLabel` (`configName / color`, null when empty). `CheckoutResponse` = `{orderId, status, total, subtotal, shippingFee, discount, paymentStatus, shippingStatus, note}`.
- After checkout the order service removes the purchased SKUs from the user's cart (`remove-purchased`, best effort, failures are only logged). For `paymentMethod` COD (case-insensitive) a shipment is created immediately (best effort): `trackingCode`, `shippingProvider`, shippingStatus CREATED and a timeline entry "Shipment created".
- `GET /api/v1/orders?paged=false|true&page=0&size=20`: default is a plain list, newest first. `paged=true` returns `{content, page, size, totalElements, totalPages}` (page >= 0, size 1-100, else 400). Summary item: `{id, status, total, paymentStatus, shippingStatus, createdAt, itemCount (sum of units), firstItem{productId, sku, productName, thumbnail}}`.
- Detail (`GET /{orderId}`) adds `note`, `trackingCode`, `shippingProvider`, `createdAt`, `updatedAt`, item `thumbnail` / `variantLabel`, `timeline[{status, message, at}]`.
- `POST /{id}/cancel` is allowed only from PENDING_PAYMENT or PAID (else 409 `INVALID_ORDER_STATE`); it releases the reservation when not PAID, cancels the shipment when a trackingCode exists and adds a timeline entry. `POST /{id}/confirm-received` is allowed only from SHIPPING (else 409 `INVALID_ORDER_STATE`) and sets DELIVERED. Another user's order -> 403, unknown -> 404.
- Internal `/internal/v1/orders/{id}/payment-status` accepts PATCH and POST (paymentService's default Feign client cannot send PATCH, so it uses POST). PAID on a CANCELED order -> 409 `INVALID_ORDER_STATE`. The first transition to PAID confirms the inventory reservation, moves PENDING_PAYMENT -> PAID and, for non-COD orders, creates the shipment (best effort).
- Internal `GET /internal/v1/orders/users/{userId}/purchased?productId=` -> `{purchased}`: true when the user has a DELIVERED order containing the product (used by reviewService).

**Payment / Shipping**
- `POST /api/v1/payments/intents/{id}/confirm` records a PAID payment (created AUTHORIZED, then set PAID directly; the gateway is simulated) and calls the order service (`PAID` -> reservation confirmed + shipment for non-COD). Repeat confirm of a CONFIRMED intent returns the same payment and re-notifies the order. Canceled intent -> 409; order service down -> 502 (safe to retry); on a processing error the order is notified FAILED and the error is rethrown.
- `GET /api/v1/shipping/fee-estimate?weight&province&district&providerCode` (all optional; unknown provider -> 400). `fee = base + weightKg x perKg + locationFee`. Response `{shippingFee, currency:"VND", estimatedDays, providerCode, baseFee, weightFee, locationFee}`.

| Provider | Base | Per kg | Days | Service level |
|---|---|---|---|---|
| GHN (default) | 25000 | 1500 | 2 | STANDARD |
| GHTK | 20000 | 1200 | 4 | ECONOMY |
| VNP | 35000 | 2000 | 1 | EXPRESS |

  Location fee: 0 for urban districts of Hanoi / Ho Chi Minh City (also 1 day faster, min 1); 5000 for other places in those two cities or an unknown district; 12000 for any other province. Names are matched ignoring diacritics and spacing (aliases hn, hcm, tphcm, saigon, ...).
- `GET /api/v1/shipping/providers` -> `[{code, serviceLevel, name}]`. `GET /api/v1/shipping/tracking/{code}` -> `{orderId, trackingCode, provider, status, eta, events[{status, message, at}]}` (404 for an unknown code).
- Internal `create-shipment` is idempotent per order (an active, non-CANCELED shipment is returned unchanged); tracking code `TRK-<uuid>`, status CREATED, ETA today + 3 days. Shipping webhooks do not update the order.

**Products / search**
- `GET /api/v1/products/search?keyword=`: case- and accent-insensitive "name contains"; other filters: `categoryId` (root or sub), `brandId`, price range, `available`, attribute filters (comma = OR); `page >= 0`, `size 1-100` (default 10), `sortBy` id/name/price, `sortDirection` asc/desc.
- `GET /api/v1/products/suggest?keyword=`: up to 10 `{type:"PRODUCT", id, text, thumbnail, price, listPrice (falls back to price), sku (cheapest SKU)}`.
- `GET /api/v1/products/compare?ids=a,b` (or repeated `ids`): 2-3 distinct ids (else 400), unknown id -> 404, products must share the same `categoryId` (else 400), result keeps the order of `ids`. Item = `{id, name, brandName, categoryId, categoryName, price, listPrice, thumbnail, averageRating, skus[{sku, color, price, stockQuantity (null if inventory is down)}], attributes[{group, name, value}]}`.
- PDP detail `warrantyMonths`: parsed from an attribute whose name contains "bao hanh" or "warranty" ("12 months", "24 thang", "1 nam"); default 12 when absent (the crawled data has none, so it is always 12 today).
- Internal `POST /internal/v1/products/reindex-search`: pages all products (`search.index.batch-size`, default 50) into searchService `POST /internal/v1/search/index/products/batch` (`{products:[..]}` -> `{indexed}`); returns `{total, indexed, failed}`; stale search documents are NOT deleted. Product create/update/delete also sync searchService (failures are logged and swallowed).

**Reviews**
- `POST /api/v1/reviews`: auto-approved (status APPROVED). `verifiedPurchase` is computed by the server from a DELIVERED order (no request field; any client value is ignored; false when the order service is down). `authorName` = user `fullName` (default "Customer"). Rules: rating 1-5, `content` empty or 15-2000 chars, at most 5 http(s) image URLs, one review per user and product (duplicate -> 409). Update/delete are author-only (403 otherwise).
- `GET /api/v1/products/{productId}/reviews`: APPROVED reviews, newest first, plus the caller's own non-approved ones when `X-User-Id` is present. Filters `rating` (1-5), `withImages=true`. Default plain list; `paged=true` -> `{items, page, size, totalElements, totalPages, hasNext}` (page default 0, size default 10, max 100).
- `vote-helpful`: once per user (idempotent 200). `report`: optional body `{reason: SPAM|OFFENSIVE|INCORRECT|OTHER (default OTHER), text <= 500}` (unknown reason -> 400), one report per user (idempotent 200); when distinct reporters reach `reviews.report-hide-threshold` (default 3) the review becomes REPORTED and disappears from public lists.
- Internal `rating-summary` counts APPROVED reviews only and returns `{productId, averageRating, totalReviews, breakdown{5..1}}`; `verify-purchase` is backed by the order `purchased` check.

**Users**
- `PUT /api/v1/users/me`: email (`^[^@\s]+@[^@\s]+\.[^@\s]+$`) and phone (VN: `^(0|\+84)(3|5|7|8|9)\d{8}$`) are validated when present (400 + `fieldErrors`); email taken -> 409.
- `PATCH /users/me/avatar`: `avatarUrl` required, http(s), max 2048. New `DELETE /api/v1/users/me/avatar` (204) clears it.
- `PATCH /users/me/password`: new password >= 8 chars with a letter and a digit; wrong current password -> 400; on success ALL refresh tokens are revoked (access tokens live up to 15 min), so the client must log in again. `reset-password` has no strength rule.
- Addresses: create requires `recipientName`, `phone` (VN), `line1`, `city`; `type` HOME (default) / OFFICE / OTHER; the first address or `defaultAddress=true` becomes the single default; PUT is a partial update that validates the provided fields; `defaultAddress=false` on the current default -> 400 (set another address as default instead); deleting the default promotes the first remaining address.

<!-- endpoints:start -->

## productService (8080)

**ArticleController** `/articles`

| Method | Path | Line | Access | Headers | Summary |
|---|---|---|---|---|---|
| POST | `/articles` | ArticleController.java:30 | ADMIN |  | Create an article |
| GET | `/articles` | ArticleController.java:36 | public |  | List all articles |
| GET | `/articles/by-category/{categoryId}` | ArticleController.java:42 | public |  | Articles by category |
| GET | `/articles/{id}` | ArticleController.java:48 | public |  | Get an article by id |
| PUT | `/articles/{id}` | ArticleController.java:54 | ADMIN |  | Update an article |
| DELETE | `/articles/{id}` | ArticleController.java:61 | ADMIN |  | Delete an article |

**BrandController** `/brand`

| Method | Path | Line | Access | Headers | Summary |
|---|---|---|---|---|---|
| POST | `/brand` | BrandController.java:23 | ADMIN |  | Create a brand |
| GET | `/brand` | BrandController.java:29 | public |  | List all brands |
| GET | `/brand/{id}` | BrandController.java:37 | public |  | Get a brand by id |
| GET | `/brand/by-category/{categoryId}` | BrandController.java:43 | public |  | Brands by category |

**InternalProductController** `/internal/v1/products`

| Method | Path | Line | Access | Headers | Summary |
|---|---|---|---|---|---|
| POST | `/internal/v1/products/reindex-search` | InternalProductController.java:25 | blocked (404) |  | Rebuild the search index |
| POST | `/internal/v1/products/batch-ids` | InternalProductController.java:31 | blocked (404) |  | Get products by a list of ids |
| GET | `/internal/v1/products/{productId}/snapshot` | InternalProductController.java:37 | blocked (404) |  | Product snapshot for orders |
| GET | `/internal/v1/products/skus/{sku}` | InternalProductController.java:44 | blocked (404) |  | SKU snapshot for orders |

**ProductCategoryController** `/product-categories`

| Method | Path | Line | Access | Headers | Summary |
|---|---|---|---|---|---|
| POST | `/product-categories` | ProductCategoryController.java:22 | ADMIN |  | Create a category |
| GET | `/product-categories` | ProductCategoryController.java:28 | public |  | List all categories |
| GET | `/product-categories/{id}` | ProductCategoryController.java:34 | public |  | Get a category by id |
| GET | `/product-categories/byParent/{parentId}` | ProductCategoryController.java:40 | public |  | Sub-categories |
| GET | `/product-categories/rootCategory` | ProductCategoryController.java:46 | public |  | Root categories |
| PUT | `/product-categories/{id}` | ProductCategoryController.java:52 | ADMIN |  | Update a category |
| DELETE | `/product-categories/{id}` | ProductCategoryController.java:59 | ADMIN |  | Delete a category |

**ProductController** `/api/v1/products`

| Method | Path | Line | Access | Headers | Summary |
|---|---|---|---|---|---|
| POST | `/api/v1/products` | ProductController.java:24 | ADMIN |  | Create a product |
| GET | `/api/v1/products` | ProductController.java:30 | public |  | List all products (summary) |
| GET | `/api/v1/products/highest-price` | ProductController.java:36 | public |  | Highest price |
| GET | `/api/v1/products/search` | ProductController.java:43 | public |  | Search and filter products |
| GET | `/api/v1/products/suggest` | ProductController.java:49 | public |  | Search suggestions |
| GET | `/api/v1/products/compare` | ProductController.java:55 | public |  | Compare products |
| GET | `/api/v1/products/storage-variants` | ProductController.java:62 | public |  | Configurations of a model by product name |
| GET | `/api/v1/products/{id}/configs` | ProductController.java:69 | public |  | Configurations of a model |
| GET | `/api/v1/products/{id}` | ProductController.java:75 | public |  | Get a product by id |
| GET | `/api/v1/products/{id}/detail` | ProductController.java:81 | public |  | Product detail (PDP) |
| PUT | `/api/v1/products/{id}` | ProductController.java:87 | ADMIN |  | Update a product |
| PATCH | `/api/v1/products/{id}/status` | ProductController.java:94 | ADMIN |  | Change product status |
| DELETE | `/api/v1/products/{id}` | ProductController.java:101 | ADMIN |  | Delete a product |

## cartService (8081)

**CartController** `/api/v1/cart`

| Method | Path | Line | Access | Headers | Summary |
|---|---|---|---|---|---|
| GET | `/api/v1/cart` | CartController.java:27 | USER or GUEST | `X-User-Id` | Get the current cart |
| POST | `/api/v1/cart/items` | CartController.java:36 | USER or GUEST | `X-User-Id` | Add an item to the cart |
| PUT | `/api/v1/cart/items/{itemId}` | CartController.java:47 | USER or GUEST | `X-User-Id` | Update a cart item |
| DELETE | `/api/v1/cart/items/{itemId}` | CartController.java:57 | USER or GUEST | `X-User-Id` | Remove an item from the cart |
| DELETE | `/api/v1/cart/items` | CartController.java:67 | USER or GUEST | `X-User-Id` | Clear the cart |
| POST | `/api/v1/cart/apply-voucher` | CartController.java:76 | USER or GUEST | `X-User-Id` | Apply a voucher |
| DELETE | `/api/v1/cart/voucher` | CartController.java:85 | USER or GUEST | `X-User-Id` | Remove the voucher |
| POST | `/api/v1/cart/select-shipping-address` | CartController.java:94 | USER or GUEST | `X-User-Id` | Select the shipping address |
| GET | `/api/v1/cart/preview-checkout` | CartController.java:102 | USER or GUEST | `X-User-Id` | Preview checkout |
| POST | `/api/v1/cart/merge-from-guest` | CartController.java:113 | USER | `X-User-Id` | Merge a guest cart into my cart |

**GuestCartController** `/api/v1/guest-cart`

| Method | Path | Line | Access | Headers | Summary |
|---|---|---|---|---|---|
| GET | `/api/v1/guest-cart/{cartToken}` | GuestCartController.java:25 | USER or GUEST |  | Get a guest cart |
| POST | `/api/v1/guest-cart/items` | GuestCartController.java:33 | USER or GUEST | `X-Cart-Token` | Add an item to a guest cart |
| POST | `/api/v1/guest-cart/merge-to-user` | GuestCartController.java:44 | USER | `X-Cart-Token`, `X-User-Id` | Merge a guest cart into the user cart |

**InternalCartController** `/internal/v1/cart`

| Method | Path | Line | Access | Headers | Summary |
|---|---|---|---|---|---|
| POST | `/internal/v1/cart/{userId}/lock-for-checkout` | InternalCartController.java:25 | blocked (404) |  | Lock a cart for checkout |
| POST | `/internal/v1/cart/{userId}/release-lock` | InternalCartController.java:34 | blocked (404) |  | Release a cart lock |
| GET | `/internal/v1/cart/{userId}/snapshot` | InternalCartController.java:42 | blocked (404) |  | Cart snapshot for checkout |
| POST | `/internal/v1/cart/{userId}/remove-purchased` | InternalCartController.java:50 | blocked (404) |  | Remove purchased lines after checkout |

## inventoryService (8082)

**InternalInventoryController** `/internal/v1/inventory`

| Method | Path | Line | Access | Headers | Summary |
|---|---|---|---|---|---|
| POST | `/internal/v1/inventory/skus/batch` | InternalInventoryController.java:23 | blocked (404) |  | Get stock for a batch of SKUs |
| POST | `/internal/v1/inventory/reservations` | InternalInventoryController.java:31 | blocked (404) |  | Create a stock reservation |
| POST | `/internal/v1/inventory/reservations/{reservationId}/confirm` | InternalInventoryController.java:40 | blocked (404) |  | Confirm a reservation |
| POST | `/internal/v1/inventory/reservations/{reservationId}/release` | InternalInventoryController.java:49 | blocked (404) |  | Release a reservation |
| PATCH | `/internal/v1/inventory/skus/{sku}/adjust` | InternalInventoryController.java:60 | blocked (404) |  | Adjust stock of a SKU |
| POST | `/internal/v1/inventory/import` | InternalInventoryController.java:69 | blocked (404) |  | Import inventory |

**InventoryController** `/api/v1/inventory`

| Method | Path | Line | Access | Headers | Summary |
|---|---|---|---|---|---|
| GET | `/api/v1/inventory/products/{productId}` | InventoryController.java:23 | USER |  | Get inventory by product |
| GET | `/api/v1/inventory/skus/{sku}` | InventoryController.java:30 | USER |  | Get inventory by SKU |

## orderService (8083)

**OrderController** `(method-level paths)`

| Method | Path | Line | Access | Headers | Summary |
|---|---|---|---|---|---|
| POST | `/api/v1/orders/checkout` | OrderController.java:34 | USER | `Idempotency-Key`, `X-User-Id` | Checkout |
| GET | `/api/v1/orders` | OrderController.java:47 | USER | `X-User-Id` | List my orders |
| GET | `/api/v1/orders/{orderId}` | OrderController.java:61 | USER | `X-User-Id` | Get an order |
| POST | `/api/v1/orders/{orderId}/cancel` | OrderController.java:75 | USER | `X-User-Id` | Cancel an order |
| POST | `/api/v1/orders/{orderId}/confirm-received` | OrderController.java:90 | USER | `X-User-Id` | Confirm an order was received |
| GET | `/api/v1/orders/{orderId}/timeline` | OrderController.java:103 | USER | `X-User-Id` | Get the order timeline |
| GET | `/api/v1/admin/orders` | OrderController.java:114 | ADMIN |  | List all orders |
| PATCH | `/api/v1/admin/orders/{orderId}/status` | OrderController.java:126 | ADMIN |  | Update an order status |
| POST | `/api/v1/admin/orders/{orderId}/manual-refund` | OrderController.java:139 | ADMIN |  | Manually refund an order |
| GET | `/internal/v1/orders/{orderId}/snapshot` | OrderController.java:148 | blocked (404) |  | Order snapshot |
| PATCH | `/internal/v1/orders/{orderId}/payment-status` | OrderController.java:159 | blocked (404) |  | Update the payment status |
| POST | `/internal/v1/orders/{orderId}/payment-status` | OrderController.java:159 | blocked (404) |  | Update the payment status |
| PATCH | `/internal/v1/orders/{orderId}/shipping-status` | OrderController.java:170 | blocked (404) |  | Update the shipping status |
| GET | `/internal/v1/orders/users/{userId}/purchased` | OrderController.java:178 | blocked (404) |  | Has the user purchased a product |

## paymentService (8084)

**InternalPaymentController** `(method-level paths)`

| Method | Path | Line | Access | Headers | Summary |
|---|---|---|---|---|---|
| POST | `/internal/v1/payments/orders/{orderId}/create` | InternalPaymentController.java:21 | blocked (404) | `Idempotency-Key` | Create a payment for an order |
| POST | `/internal/v1/payments/orders/{orderId}/capture` | InternalPaymentController.java:31 | blocked (404) | `Idempotency-Key` | Capture the payment of an order |
| POST | `/internal/v1/payments/orders/{orderId}/cancel` | InternalPaymentController.java:40 | blocked (404) |  | Cancel the payment of an order |
| POST | `/internal/v1/payments/orders/{orderId}/refund` | InternalPaymentController.java:48 | blocked (404) | `Idempotency-Key` | Refund the payment of an order |
| POST | `/internal/v1/payments/webhooks/{provider}` | InternalPaymentController.java:58 | blocked (404) |  | Payment provider webhook |

**PaymentController** `(method-level paths)`

| Method | Path | Line | Access | Headers | Summary |
|---|---|---|---|---|---|
| POST | `/api/v1/payments/intents` | PaymentController.java:23 | USER | `Idempotency-Key` | Create a payment intent |
| POST | `/api/v1/payments/intents/{paymentIntentId}/confirm` | PaymentController.java:34 | USER |  | Confirm a payment intent |
| GET | `/api/v1/payments/{paymentId}` | PaymentController.java:42 | USER |  | Get a payment |

## shippingService (8085)

**InternalShippingController** `(method-level paths)`

| Method | Path | Line | Access | Headers | Summary |
|---|---|---|---|---|---|
| POST | `/internal/v1/shipping/orders/{orderId}/create-shipment` | InternalShippingController.java:21 | blocked (404) |  | Create a shipment for an order |
| POST | `/internal/v1/shipping/orders/{orderId}/cancel-shipment` | InternalShippingController.java:29 | blocked (404) |  | Cancel the shipment of an order |
| GET | `/internal/v1/shipping/orders/{orderId}/status` | InternalShippingController.java:36 | blocked (404) |  | Get the shipment status of an order |
| POST | `/internal/v1/shipping/webhooks/{provider}` | InternalShippingController.java:44 | blocked (404) |  | Carrier webhook |

**ShippingController** `(method-level paths)`

| Method | Path | Line | Access | Headers | Summary |
|---|---|---|---|---|---|
| GET | `/api/v1/shipping/fee-estimate` | ShippingController.java:26 | USER |  | Estimate shipping fee |
| GET | `/api/v1/shipping/providers` | ShippingController.java:36 | USER |  | List shipping providers |
| GET | `/api/v1/shipping/tracking/{trackingCode}` | ShippingController.java:44 | USER |  | Track a shipment |

## userService (8086)

**InternalUserController** `(method-level paths)`

| Method | Path | Line | Access | Headers | Summary |
|---|---|---|---|---|---|
| GET | `/internal/v1/users/{userId}/summary` | InternalUserController.java:23 | blocked (404) |  | Get user summary |
| POST | `/internal/v1/users/batch-summary` | InternalUserController.java:30 | blocked (404) |  | Batch user summaries |

**UserController** `(method-level paths)`

| Method | Path | Line | Access | Headers | Summary |
|---|---|---|---|---|---|
| POST | `/api/v1/auth/register` | UserController.java:30 | public |  | Register a new account |
| POST | `/api/v1/auth/login` | UserController.java:39 | public |  | Log in |
| POST | `/api/v1/auth/refresh-token` | UserController.java:47 | public |  | Refresh tokens |
| POST | `/api/v1/auth/guest-token` | UserController.java:53 | public |  | Issue a guest token |
| POST | `/api/v1/auth/logout` | UserController.java:61 | public |  | Log out |
| POST | `/api/v1/auth/forgot-password` | UserController.java:70 | public |  | Request a password reset OTP |
| POST | `/api/v1/auth/reset-password` | UserController.java:79 | public |  | Reset password |
| POST | `/api/v1/auth/verify-otp` | UserController.java:89 | public |  | Verify a password reset OTP |
| GET | `/api/v1/users/me` | UserController.java:98 | USER | `X-User-Id` | Get my profile |
| PUT | `/api/v1/users/me` | UserController.java:108 | USER | `X-User-Id` | Update my profile |
| PATCH | `/api/v1/users/me/avatar` | UserController.java:118 | USER | `X-User-Id` | Update my avatar |
| DELETE | `/api/v1/users/me/avatar` | UserController.java:128 | USER | `X-User-Id` | Remove my avatar |
| PATCH | `/api/v1/users/me/password` | UserController.java:139 | USER | `X-User-Id` | Change my password |
| GET | `/api/v1/users/me/addresses` | UserController.java:149 | USER | `X-User-Id` | List my addresses |
| POST | `/api/v1/users/me/addresses` | UserController.java:159 | USER | `X-User-Id` | Add an address |
| PUT | `/api/v1/users/me/addresses/{addressId}` | UserController.java:170 | USER | `X-User-Id` | Update an address |
| DELETE | `/api/v1/users/me/addresses/{addressId}` | UserController.java:181 | USER | `X-User-Id` | Delete an address |
| GET | `/api/v1/admin/users` | UserController.java:191 | ADMIN |  | Admin: list users |
| GET | `/api/v1/admin/users/{userId}` | UserController.java:200 | ADMIN |  | Admin: get a user |
| PATCH | `/api/v1/admin/users/{userId}/status` | UserController.java:210 | ADMIN |  | Admin: update user status |

## reviewService (8087)

**ReviewController** `(method-level paths)`

| Method | Path | Line | Access | Headers | Summary |
|---|---|---|---|---|---|
| POST | `/api/v1/reviews` | ReviewController.java:29 | USER | `X-User-Id` | Create a review |
| PUT | `/api/v1/reviews/{reviewId}` | ReviewController.java:42 | USER | `X-User-Id` | Update a review |
| DELETE | `/api/v1/reviews/{reviewId}` | ReviewController.java:55 | USER | `X-User-Id` | Delete a review |
| GET | `/api/v1/products/{productId}/reviews` | ReviewController.java:65 | public | `X-User-Id` | List reviews of a product |
| POST | `/api/v1/reviews/{reviewId}/vote-helpful` | ReviewController.java:83 | USER | `X-User-Id` | Vote a review as helpful |
| POST | `/api/v1/reviews/{reviewId}/report` | ReviewController.java:95 | USER | `X-User-Id` | Report a review |
| GET | `/api/v1/admin/reviews` | ReviewController.java:106 | ADMIN |  | List all reviews (admin) |
| PATCH | `/api/v1/admin/reviews/{reviewId}/approve` | ReviewController.java:116 | ADMIN |  | Approve a review (admin) |
| PATCH | `/api/v1/admin/reviews/{reviewId}/reject` | ReviewController.java:126 | ADMIN |  | Reject a review (admin) |
| GET | `/internal/v1/reviews/products/{productId}/rating-summary` | ReviewController.java:133 | blocked (404) |  | Rating summary of a product |
| POST | `/internal/v1/reviews/verify-purchase` | ReviewController.java:141 | blocked (404) |  | Verify a purchase |

## searchService (8088)

**SearchController** `(method-level paths)`

| Method | Path | Line | Access | Headers | Summary |
|---|---|---|---|---|---|
| GET | `/api/v1/search/products` | SearchController.java:21 | public |  | Search products |
| GET | `/api/v1/search/suggest` | SearchController.java:27 | public |  | Suggest keywords |
| GET | `/api/v1/search/trending-keywords` | SearchController.java:33 | public |  | Trending keywords |
| GET | `/api/v1/search/filter-metadata` | SearchController.java:39 | public |  | Filter metadata |
| POST | `/internal/v1/search/index/products` | SearchController.java:47 | blocked (404) |  | Index a product |
| POST | `/internal/v1/search/index/products/batch` | SearchController.java:55 | blocked (404) |  | Index many products |
| DELETE | `/internal/v1/search/index/products/{productId}` | SearchController.java:62 | blocked (404) |  | Remove a product from the index |
| POST | `/internal/v1/search/reindex/full` | SearchController.java:69 | blocked (404) |  | Index status after a rebuild |

## notificationService (8089)

**NotificationController** `(method-level paths)`

| Method | Path | Line | Access | Headers | Summary |
|---|---|---|---|---|---|
| POST | `/internal/v1/notifications/send-email` | NotificationController.java:25 | blocked (404) |  | Send an email |
| POST | `/internal/v1/notifications/send-sms` | NotificationController.java:33 | blocked (404) |  | Send an SMS |
| POST | `/internal/v1/notifications/send-push` | NotificationController.java:41 | blocked (404) |  | Send a push notification |
| POST | `/internal/v1/notifications/templates/render` | NotificationController.java:50 | blocked (404) |  | Render a template |
| GET | `/internal/v1/notifications/{messageId}/status` | NotificationController.java:58 | blocked (404) |  | Get delivery status of a message |
| POST | `/api/v1/admin/notification-templates` | NotificationController.java:68 | ADMIN |  | Create a notification template (admin) |
| PUT | `/api/v1/admin/notification-templates/{templateId}` | NotificationController.java:79 | ADMIN |  | Update a notification template (admin) |
| GET | `/api/v1/admin/notification-templates` | NotificationController.java:89 | ADMIN |  | List notification templates (admin) |

## analyticsService (8090)

**AnalyticsController** `(method-level paths)`

| Method | Path | Line | Access | Headers | Summary |
|---|---|---|---|---|---|
| POST | `/internal/v1/analytics/events` | AnalyticsController.java:22 | blocked (404) |  | Ingest an analytics event |
| POST | `/internal/v1/analytics/orders/snapshot` | AnalyticsController.java:30 | blocked (404) |  | Ingest an order snapshot |
| POST | `/internal/v1/analytics/products/snapshot` | AnalyticsController.java:38 | blocked (404) |  | Ingest a product snapshot |
| GET | `/api/v1/admin/analytics/kpi-overview` | AnalyticsController.java:47 | ADMIN |  | KPI overview (admin) |
| GET | `/api/v1/admin/analytics/revenue` | AnalyticsController.java:56 | ADMIN |  | Revenue report (admin) |
| GET | `/api/v1/admin/analytics/top-products` | AnalyticsController.java:65 | ADMIN |  | Top products (admin) |
| GET | `/api/v1/admin/analytics/conversion-funnel` | AnalyticsController.java:74 | ADMIN |  | Conversion funnel (admin) |
| GET | `/api/v1/admin/analytics/search-keywords` | AnalyticsController.java:83 | ADMIN |  | Search keyword report (admin) |

<!-- endpoints:end -->

Notes for the table above: rows added by hand for the 2026-12-18 changes carry the line numbers found at that time; the generator refreshes every line number and the total.

