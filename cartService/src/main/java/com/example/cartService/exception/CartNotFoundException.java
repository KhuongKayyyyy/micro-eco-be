package com.example.cartService.exception;

import com.example.shared.exception.NotFoundException;

public class CartNotFoundException extends NotFoundException {
    public CartNotFoundException(String userId) {
        super("Cart not found for user: " + userId);
    }
}
