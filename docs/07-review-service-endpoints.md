# Review Service - endpoint can co

## Customer API
1. `POST /api/v1/reviews`
2. `PUT /api/v1/reviews/{reviewId}`
3. `DELETE /api/v1/reviews/{reviewId}`
4. `GET /api/v1/products/{productId}/reviews`
5. `POST /api/v1/reviews/{reviewId}/vote-helpful`
6. `POST /api/v1/reviews/{reviewId}/report`

## Moderation API
1. `GET /api/v1/admin/reviews`
2. `PATCH /api/v1/admin/reviews/{reviewId}/approve`
3. `PATCH /api/v1/admin/reviews/{reviewId}/reject`

## Internal API
1. `GET /internal/v1/reviews/products/{productId}/rating-summary`
2. `POST /internal/v1/reviews/verify-purchase`
