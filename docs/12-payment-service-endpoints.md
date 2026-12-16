# Payment Service (can them moi) - endpoint can co

## Customer API
1. `POST /api/v1/payments/intents`
2. `POST /api/v1/payments/intents/{paymentIntentId}/confirm`
3. `GET /api/v1/payments/{paymentId}`

## Internal API
1. `POST /internal/v1/payments/orders/{orderId}/create`
2. `POST /internal/v1/payments/orders/{orderId}/capture`
3. `POST /internal/v1/payments/orders/{orderId}/cancel`
4. `POST /internal/v1/payments/orders/{orderId}/refund`

## Webhook
1. `POST /internal/v1/payments/webhooks/{provider}`

## Reliability
- Bat buoc idempotency-key cho create/capture/refund.
- Luu bang doi soat gateway transaction.
