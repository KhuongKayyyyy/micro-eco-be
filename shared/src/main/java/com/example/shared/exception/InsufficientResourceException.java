package com.example.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a resource is insufficient to complete an operation
 * (e.g. not enough stock, insufficient balance). Maps to HTTP 409.
 */
public class InsufficientResourceException extends ApplicationException {

    public InsufficientResourceException(String message) {
        super(message, HttpStatus.CONFLICT, "INSUFFICIENT_RESOURCE");
    }
}
