package com.example.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * Base class for all application-specific exceptions. Carries an HTTP status
 * and a machine-readable error code so the {@code GlobalExceptionHandler} can
 * build a consistent {@code ApiResponse}.
 */
public abstract class ApplicationException extends RuntimeException {

    private final HttpStatus status;
    private final String errorCode;

    protected ApplicationException(String message, HttpStatus status, String errorCode) {
        super(message);
        this.status = status;
        this.errorCode = errorCode;
    }

    protected ApplicationException(String message, HttpStatus status, String errorCode, Throwable cause) {
        super(message, cause);
        this.status = status;
        this.errorCode = errorCode;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getErrorCode() {
        return errorCode;
    }
}
