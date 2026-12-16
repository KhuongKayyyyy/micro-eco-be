# Product Service - endpoint can co

## Hien co trong source
- `POST /products`
- `GET /products`
- `GET /products/search`
- `GET /products/highest-price`
- `GET /products/{id}`
- `PUT /products/{id}`
- `DELETE /products/{id}`
- `POST /brand`, `GET /brand`, `GET /brand/{id}`, `GET /brand/by-category/{categoryId}`
- `POST /product-categories`, `GET /product-categories`, `GET /product-categories/{id}`, `GET /product-categories/byParent/{parentId}`, `GET /product-categories/rootCategory`, `PUT /product-categories/{id}`, `DELETE /product-categories/{id}`
- `POST /articles`, `GET /articles`, `GET /articles/{id}`, `GET /articles/by-category/{categoryId}`, `PUT /articles/{id}`, `DELETE /articles/{id}`

## Can bo sung de dat muc e-commerce
1. `GET /api/v1/products/{id}/detail` - product detail day du (gia, khuyen mai, ton kho, rating).
2. `GET /api/v1/products/{id}/variants` - danh sach SKU/variant.
3. `POST /api/v1/products/{id}/variants` - tao variant.
4. `PATCH /api/v1/products/{id}/status` - active/inactive/discontinued.
5. `GET /api/v1/products/suggest` - goi y search suggestion.
6. `GET /api/v1/products/compare` - so sanh nhieu product.
7. `GET /api/v1/categories/tree` - tree category cho menu.
8. `GET /api/v1/brands/top` - top brand theo doanh thu/traffic.
9. `POST /internal/v1/products/batch-ids` - query nhanh theo list id cho order/cart.
10. `GET /internal/v1/products/{sku}/snapshot` - lay snapshot immutable cho order item.

## Contract data quan trong
- Product snapshot: `productId`, `sku`, `name`, `brand`, `thumbnail`, `listPrice`, `salePrice`, `vat`, `warrantyMonths`.
- Search/filter support: keyword, category, brand, priceRange, sort, page, size.
