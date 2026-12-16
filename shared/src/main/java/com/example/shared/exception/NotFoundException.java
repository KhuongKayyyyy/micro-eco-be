package com.example.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a requested resource cannot be found. Maps to HTTP 404.
 */
public class NotFoundException extends ApplicationException {

    public NotFoundException(String message) {
        super(message, HttpStatus.NOT_FOUND, "NOT_FOUND");
    }

    public NotFoundException(String resource, String id) {
        super(resource + " not found: " + id, HttpStatus.NOT_FOUND, "NOT_FOUND");
    }
}
