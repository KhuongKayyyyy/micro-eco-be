# 07 - cellphones.com.vn architecture vs micro-eco (research 2026-12-16)

Observed from the public site (HTTP headers, HTML/RSC payload, JSON-LD, robots/sitemap, browser network log while
browsing listing / sort / PDP). Nothing behind login was accessed.

## 1. What cellphones does

| Area | Observation |
|---|---|
| Frontend | Next.js App Router (RSC streaming `self.__next_f`, `?_rsc=` fetches, `text/x-component`), assets under `/next/_next`. Every page SSR, HTML `Cache-Control: private, no-store`. |
| Edge | BytePlus CDN (`server: Byte-nginx`, `via: cache..oversea-VN-HAN11 / HCM20`) - edge nodes in Hanoi and HCMC, gzip, HSTS, CSP. Fonts preloaded via `Link` header. |
| Legacy | Magento heritage: Magento robots.txt, `.html` URLs, `url_key/url_path`, numeric ids (category 380 = Laptop, product 125703), configurable `parent_id` + `childProductIds`. |
| API gateway | `api.cellphones.com.vn` with path routing to many services and several versions alive at once: `/v2/graphql/query` (catalog, flash-sale groups), `/graphql-dashboard` (CMS banners/menus), `/graphql-customer` (comments), `/session`, `/location/v1/by-ip`, `/v4/payment-installment/installment-offers`, `/v6/calculate-trade-in`, `/product/voucher-spin-game/...`, `/minigame-flip-card/vouchers/list`, `/recommendation/v1/tracking`. Other domains: `api.smember.com.vn/sso/v1/auth/guest-token` (SSO/loyalty), `api.sforum.vn/graphql` (blog). |
| Auth | Anonymous users get a **guest JWT** (`sub=SESSION_GUEST_<uuid>`, ~30 days) and send `Authorization: Bearer` on every API call. Invisible reCAPTCHA v3. |
| Request context | Prices/offers depend on `company_id` (tenant/store chain), `province_id` (region), `customer_level` (guest / Smember tier). |
| Product model | Configurable parent (e.g. 125698) + one child product per config, each child has its own URL, id, SKU, price. Colors are options of a child. A product belongs to many categories (`categories: [380,5,1054,1056,...]`). |
| Pricing / promo | Price shown = base price, everything else is computed by separate services at read time: time-boxed flash-sale groups (`sale_off_group`), vouchers by customer level/category/province, installment offers, trade-in, member/student discounts. |
| Listing | First 20 items server-rendered, "show more" appends; sort/filter are URL query params (`?order=filter_price&dir=asc`) re-rendered by RSC. `robots.txt` disallows `/*?*` so filtered URLs are not indexed; `canonical` on every page. |
| SEO | JSON-LD: BreadcrumbList; category = Product + AggregateOffer + FAQPage; PDP = Product + Offer + PropertyValue specs + AggregateRating. Sitemap index split into category/product sitemaps. |
| Images | imgproxy-style on-the-fly resize on `cdn2`: `/insecure/rs:fill:{w}:{h}/q:{q}/plain/{origin}`; banners on a separate `media-asset` host; lazy loading. |
| PDP extras | Store stock by province/district (nearest shops, distance), comments/reviews, recommendation tracking event `view_item`. |

## 2. Gap analysis and recommendations for micro-eco

Priority: H = do next, M = soon, L = nice to have.

| # | Topic | micro-eco today | Recommendation | P |
|---|---|---|---|---|
| 1 | Single entry point | Clients call 11 services on 11 ports; no gateway | Add `api-gateway` (Spring Cloud Gateway): routing `/api/v1/{service}/**`, CORS, JWT validation, rate limit (Redis), inject `X-User-Id` / correlation id. Internal `/internal/v1/**` not routed. | H |
| 2 | Identity / sessions | Login returns random UUID tokens, services trust `X-User-Id` header | userService issues JWT (access + refresh); gateway validates. Issue a **guest token** so anonymous carts/vouchers work like cellphones. | H |
| 3 | Trusted prices | `OrderService.createCheckout` uses `unitPrice` sent by the client | Order must take price from product snapshot (`/internal/v1/products/{id}/snapshot`) + promotion service, never from the request. | H |
| 4 | Variant = SKU | `variants[]` embedded; only the current CONFIG has a price; no per-variant stock | Make each CONFIG a sellable SKU (sku, price, listPrice, stock, link); COLOR as an option of a SKU. inventoryService and order items reference `sku`. | H |
| 5 | Promotion engine | Voucher logic inside cartService; product has static price/listPrice | Separate `promotion-service`: flash-sale groups with time window, vouchers by user tier/category/region, computed at read time; cart/order call it. | M |
| 6 | Mocked PDP data | `getDetailById` returns stock=100, rating=4.5, totalReviews=0 hard-coded | Aggregate real data: inventory (stock by SKU), review (rating summary), promotion. Either a BFF/aggregator endpoint or parallel calls with Resilience4j fallbacks. | M |
| 7 | Caching | Redis in docker-compose but unused; no HTTP cache headers | Redis cache for category tree, brand list, product detail (evict on update); `Cache-Control`/`ETag` on public GET catalog endpoints so a CDN can cache them. | M |
| 8 | Images | Stores cellphones CDN URLs (hot-linking: can break any time, legal risk) | Copy images to own storage (MinIO/S3) and serve through imgproxy/thumbor with size params like `rs:fill:300:300`. | M |
| 9 | Facets | `/search` filters by attribute text regex; facets only in searchService | Normalised filter attributes (ramGb, storageGb, chip, screenInch, os) + facet counts in the search response; move heavy search to searchService/Elasticsearch later. | M |
| 10 | SEO-friendly ids | Mongo ObjectId in URLs only | Add `slug` (unique) to product/category/brand + `GET /by-slug/{slug}`; frontend URLs `/laptop/gaming`, `/macbook-air-m5-16gb-512gb`. | M |
| 11 | Region awareness | Single price/stock everywhere | `province_id` in inventory (stock per warehouse/store) and shipping fee/ETA; optional regional price lists. | L |
| 12 | API versioning | `/api/v1` already, some controllers without prefix (`/brand`, `/articles`, `/product-categories`) | Move them under `/api/v1/...`; keep old paths temporarily; version per service like cellphones (v2/v4/v6 coexist). | L |
| 13 | Bot / abuse protection | none | Rate limit at gateway; captcha on register/login/checkout. | L |
| 14 | Tracking | analyticsService has `/internal/v1/analytics/events` | Expose a public `POST /api/v1/tracking` (view_item, add_to_cart) through the gateway -> analytics + future recommendation. | L |

Already good in micro-eco (keep): idempotency keys on checkout/payment, correlation id + Zipkin tracing, shared error envelope,
many-to-many `subCategoryIds` (matches cellphones' multi-category model), per-service databases.
