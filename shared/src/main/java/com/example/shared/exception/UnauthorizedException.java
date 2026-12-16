package com.example.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when authentication fails or credentials are invalid. Maps to HTTP 401.
 */
public class UnauthorizedException extends ApplicationException {

    public UnauthorizedException(String message) {
        super(message, HttpStatus.UNAUTHORIZED, "UNAUTHORIZED");
    }
}
