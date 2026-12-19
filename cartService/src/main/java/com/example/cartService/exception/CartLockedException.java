package com.example.cartService.exception;

import com.example.shared.exception.ConflictException;

/** Maps to HTTP 409 with code CART_LOCKED. */
public class CartLockedException extends ConflictException {
    public CartLockedException(String userId) {
        super("CART_LOCKED", "Cart is locked for checkout. User: " + userId);
    }
}
