package com.example.shared.exception;

import org.springframework.http.HttpStatus;

import java.util.List;

/**
 * Base class for all application-specific exceptions. Carries an HTTP status
 * and a machine-readable error code so the {@code GlobalExceptionHandler} can
 * build a consistent {@code ApiResponse}.
 */
public abstract class ApplicationException extends RuntimeException {

    private final HttpStatus status;
    private final String errorCode;
    private final List<?> details;

    protected ApplicationException(String message, HttpStatus status, String errorCode) {
        this(message, status, errorCode, (List<?>) null);
    }

    protected ApplicationException(String message, HttpStatus status, String errorCode, List<?> details) {
        super(message);
        this.status = status;
        this.errorCode = errorCode;
        this.details = details;
    }

    protected ApplicationException(String message, HttpStatus status, String errorCode, Throwable cause) {
        super(message, cause);
        this.status = status;
        this.errorCode = errorCode;
        this.details = null;
    }

    public List<?> getDetails() {
        return details;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getErrorCode() {
        return errorCode;
    }
}
