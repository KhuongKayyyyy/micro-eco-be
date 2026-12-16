package com.example.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when input fails business validation. Maps to HTTP 400.
 */
public class ValidationException extends ApplicationException {

    public ValidationException(String message) {
        super(message, HttpStatus.BAD_REQUEST, "VALIDATION_ERROR");
    }
}
