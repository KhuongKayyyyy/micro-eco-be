# Analytics Service - endpoint can co

## Internal ingest API
1. `POST /internal/v1/analytics/events`
2. `POST /internal/v1/analytics/orders/snapshot`
3. `POST /internal/v1/analytics/products/snapshot`

## Dashboard API (admin)
1. `GET /api/v1/admin/analytics/kpi-overview`
2. `GET /api/v1/admin/analytics/revenue`
3. `GET /api/v1/admin/analytics/top-products`
4. `GET /api/v1/admin/analytics/conversion-funnel`
5. `GET /api/v1/admin/analytics/search-keywords`

## Data model goi y
- Event-level (append only), rollup theo ngay/tuan/thang.
