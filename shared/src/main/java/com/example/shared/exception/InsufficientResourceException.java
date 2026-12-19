package com.example.shared.exception;

import org.springframework.http.HttpStatus;

import java.util.List;

/**
 * Thrown when a resource is insufficient to complete an operation
 * (e.g. not enough stock, insufficient balance). Maps to HTTP 409.
 */
public class InsufficientResourceException extends ApplicationException {

    public InsufficientResourceException(String message) {
        super(message, HttpStatus.CONFLICT, "INSUFFICIENT_RESOURCE");
    }

    /** Variant carrying structured details (for stock: sku, requested, available) in the error envelope. */
    public InsufficientResourceException(String message, List<?> details) {
        super(message, HttpStatus.CONFLICT, "INSUFFICIENT_RESOURCE", details);
    }
}
