package com.example.cartService.exception;

public class ItemNotFoundException extends RuntimeException {
    public ItemNotFoundException(String itemId) {
        super("Item not found in cart: " + itemId);
    }
}
