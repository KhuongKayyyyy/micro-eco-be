package com.example.shared.exception;

import org.springframework.http.HttpStatus;

import java.util.List;

/**
 * Thrown when an operation conflicts with the current state of a resource
 * (e.g. duplicate key, concurrent modification). Maps to HTTP 409.
 */
public class ConflictException extends ApplicationException {

    public ConflictException(String message) {
        super(message, HttpStatus.CONFLICT, "CONFLICT");
    }

    /** Conflict with a specific machine-readable code, e.g. INVALID_ORDER_STATE. */
    public ConflictException(String errorCode, String message) {
        super(message, HttpStatus.CONFLICT, errorCode);
    }

    public ConflictException(String errorCode, String message, List<?> details) {
        super(message, HttpStatus.CONFLICT, errorCode, details);
    }
}
