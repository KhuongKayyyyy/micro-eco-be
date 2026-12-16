# Redis strategy cho microservice e-commerce

## Redis dung cho gi
1. **Cache read-heavy**: product detail, category tree, brand list.
2. **Session/token blocklist**: logout/revoke token.
3. **Rate-limit counter**: key theo `ip:user:endpoint`.
4. **Distributed lock**: lock cart checkout, lock inventory reservation.
5. **Idempotency store**: ket qua request checkout/payment theo key.
6. **Pub/Sub nhe**: invalidation cache noi bo.

## Key design mau
- `product:detail:{productId}`
- `category:tree:v1`
- `cart:lock:{userId}`
- `rate:auth:{ip}`
- `idempotency:checkout:{key}`

## TTL de xuat
- Product detail: 5-15 phut.
- Category tree/brand: 30-60 phut.
- Cart lock: 30-120 giay.
- Idempotency key: 24 gio.
- Rate-limit key: theo window (30-60 giay, 1 phut, 5 phut).

## Luu y production
- Khong cache du lieu thanh toan nhay cam.
- Bat persistence AOF/RDB theo RPO.
- Tach Redis namespace cho cache va critical key.
