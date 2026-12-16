# Cart Service - endpoint can co

## Cart cua user
1. `GET /api/v1/cart`
2. `POST /api/v1/cart/items`
3. `PUT /api/v1/cart/items/{itemId}`
4. `DELETE /api/v1/cart/items/{itemId}`
5. `DELETE /api/v1/cart/items`
6. `POST /api/v1/cart/apply-voucher`
7. `DELETE /api/v1/cart/voucher`
8. `POST /api/v1/cart/select-shipping-address`
9. `GET /api/v1/cart/preview-checkout`

## Guest cart
1. `GET /api/v1/guest-cart/{cartToken}`
2. `POST /api/v1/guest-cart/items`
3. `POST /api/v1/guest-cart/merge-to-user`

## Internal
1. `POST /internal/v1/cart/{userId}/lock-for-checkout`
2. `POST /internal/v1/cart/{userId}/release-lock`
3. `GET /internal/v1/cart/{userId}/snapshot`
