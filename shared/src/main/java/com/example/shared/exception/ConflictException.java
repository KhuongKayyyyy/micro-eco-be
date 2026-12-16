package com.example.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when an operation conflicts with the current state of a resource
 * (e.g. duplicate key, concurrent modification). Maps to HTTP 409.
 */
public class ConflictException extends ApplicationException {

    public ConflictException(String message) {
        super(message, HttpStatus.CONFLICT, "CONFLICT");
    }
}
