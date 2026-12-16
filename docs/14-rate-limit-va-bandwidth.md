# Rate limit va bandwidth strategy

## Muc tieu
- Chong spam/bruteforce/login abuse.
- Bao ve API hot path (search, cart, checkout).
- Dam bao fair-use cho client app va seller/admin.

## Chien luoc rate limit
1. **Gateway-level token bucket** (Redis-backed).
2. **Per IP + per user + per API key**.
3. **Sliding window** cho endpoint auth nhay cam.
4. Header tra ve: `X-RateLimit-*`, `Retry-After`.

## Muc de xuat
- Auth APIs: 5 req/phut/IP (burst 10).
- Search APIs: 120 req/phut/user (burst 60).
- Checkout/payment: 10 req/phut/user + idempotency-key.
- Admin APIs: 60 req/phut/user.

## Bandwidth control
- Gioi han kich thuoc payload upload (review image, avatar).
- Bat gzip/brotli tai gateway.
- Bat cache-control + ETag cho GET static-like.
- Paginate bat buoc (`page`, `size`) va max `size`.
