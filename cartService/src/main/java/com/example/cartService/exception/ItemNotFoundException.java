package com.example.cartService.exception;

import com.example.shared.exception.NotFoundException;

public class ItemNotFoundException extends NotFoundException {
    public ItemNotFoundException(String itemId) {
        super("Item not found in cart: " + itemId);
    }
}
