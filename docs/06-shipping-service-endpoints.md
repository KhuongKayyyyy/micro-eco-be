# Shipping Service - endpoint can co

## Customer API
1. `GET /api/v1/shipping/fee-estimate`
2. `GET /api/v1/shipping/providers`
3. `GET /api/v1/shipping/tracking/{trackingCode}`

## Order integration
1. `POST /internal/v1/shipping/orders/{orderId}/create-shipment`
2. `POST /internal/v1/shipping/orders/{orderId}/cancel-shipment`
3. `GET /internal/v1/shipping/orders/{orderId}/status`

## Webhook
1. `POST /internal/v1/shipping/webhooks/{provider}`

## Core fields
- `provider`, `serviceLevel`, `trackingCode`, `eta`, `shippingFee`, `codAmount`.
