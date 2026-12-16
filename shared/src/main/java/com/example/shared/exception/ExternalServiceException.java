package com.example.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a call to an external or downstream service fails.
 * Maps to HTTP 502.
 */
public class ExternalServiceException extends ApplicationException {

    public ExternalServiceException(String message) {
        super(message, HttpStatus.BAD_GATEWAY, "EXTERNAL_SERVICE_ERROR");
    }

    public ExternalServiceException(String message, Throwable cause) {
        super(message, HttpStatus.BAD_GATEWAY, "EXTERNAL_SERVICE_ERROR", cause);
    }
}
