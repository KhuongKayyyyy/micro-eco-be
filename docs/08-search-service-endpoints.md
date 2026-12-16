# Search Service - endpoint can co

## Public API
1. `GET /api/v1/search/products`
2. `GET /api/v1/search/suggest`
3. `GET /api/v1/search/trending-keywords`
4. `GET /api/v1/search/filter-metadata`

## Internal API
1. `POST /internal/v1/search/index/products`
2. `DELETE /internal/v1/search/index/products/{productId}`
3. `POST /internal/v1/search/reindex/full`

## Luu y
- Nen dung OpenSearch/Elasticsearch cho full-text + typo tolerance.
- Dung event tu product/review/order de cap nhat index near-real-time.
