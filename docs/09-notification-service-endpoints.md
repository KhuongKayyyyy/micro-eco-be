# Notification Service - endpoint can co

## Internal API
1. `POST /internal/v1/notifications/send-email`
2. `POST /internal/v1/notifications/send-sms`
3. `POST /internal/v1/notifications/send-push`
4. `POST /internal/v1/notifications/templates/render`
5. `GET /internal/v1/notifications/{messageId}/status`

## Admin API
1. `POST /api/v1/admin/notification-templates`
2. `PUT /api/v1/admin/notification-templates/{templateId}`
3. `GET /api/v1/admin/notification-templates`

## Event-driven
- Tieu thu event: `OrderPlaced`, `PaymentSucceeded`, `OrderShipped`, `OrderDelivered`, `RefundCompleted`.
