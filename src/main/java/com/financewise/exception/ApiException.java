package com.financewise.exception;

import org.springframework.http.HttpStatus;

/**
 * Domain/application exception carrying an HTTP status code for JSON responses.
 */
public class ApiException extends RuntimeException {

    private final HttpStatus status;

    public ApiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
