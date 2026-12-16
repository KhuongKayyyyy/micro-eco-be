package com.example.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when an authenticated caller lacks permission for an action.
 * Maps to HTTP 403.
 */
public class ForbiddenException extends ApplicationException {

    public ForbiddenException(String message) {
        super(message, HttpStatus.FORBIDDEN, "FORBIDDEN");
    }
}
