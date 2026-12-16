# User Service - endpoint can co

## Public/Auth
1. `POST /api/v1/auth/register`
2. `POST /api/v1/auth/login`
3. `POST /api/v1/auth/refresh-token`
4. `POST /api/v1/auth/logout`
5. `POST /api/v1/auth/forgot-password`
6. `POST /api/v1/auth/reset-password`
7. `POST /api/v1/auth/verify-otp`

## User profile
1. `GET /api/v1/users/me`
2. `PUT /api/v1/users/me`
3. `PATCH /api/v1/users/me/avatar`
4. `PATCH /api/v1/users/me/password`
5. `GET /api/v1/users/me/addresses`
6. `POST /api/v1/users/me/addresses`
7. `PUT /api/v1/users/me/addresses/{addressId}`
8. `DELETE /api/v1/users/me/addresses/{addressId}`

## Admin/Internal
1. `GET /api/v1/admin/users`
2. `GET /api/v1/admin/users/{userId}`
3. `PATCH /api/v1/admin/users/{userId}/status`
4. `GET /internal/v1/users/{userId}/summary`
5. `POST /internal/v1/users/batch-summary`
