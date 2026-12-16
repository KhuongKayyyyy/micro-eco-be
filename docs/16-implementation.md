# Implementation da hien thuc

## Pham vi da bo sung
- `userService`: auth, profile, address, admin user, internal summary.
- `orderService`: checkout, tra cuu don, timeline, admin update, internal payment/shipping sync.
- `shippingService`: fee estimate, providers, tracking, shipment lifecycle, webhook.
- `reviewService`: CRUD review, helpful/report, moderation, rating summary.
- `searchService`: search index, search/suggest, trending keywords, metadata.
- `notificationService`: send email/sms/push, render template, template CRUD.
- `analyticsService`: ingest event/snapshot, dashboard KPI, revenue, top products, funnel.
- `paymentService`: payment intent, confirm, capture, cancel, refund, webhook.

## Chinh sach chung
- Public API di qua `/api/v1/...`.
- Internal API di qua `/internal/v1/...`.
- Checkout/payment dung `Idempotency-Key`.
- User-scoped endpoints nhan `X-User-Id`.

## Luu y ky thuat
- Toan bo module da chuyen ve Java 17 de phu hop moi truong build hien tai.
- Cac service skeleton da duoc thay bang implement co the chay duoc bang in-memory state.
- Product service da hoan thanh status update va bo cac placeholder co anh huong truc tiep.
