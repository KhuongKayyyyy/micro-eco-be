package com.example.cartService.exception;

public class CartLockedException extends RuntimeException {
    public CartLockedException(String userId) {
        super("Cart is locked for checkout. User: " + userId);
    }
}
