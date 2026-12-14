package com.financewise.dto;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Consistent JSON error payload returned by {@link com.financewise.exception.GlobalExceptionHandler}.
 */
public record ApiErrorResponse(
        int status,
        String error,
        String message,
        Map<String, String> fieldErrors,
        LocalDateTime timestamp
) {
    public static ApiErrorResponse of(int status, String error, String message, Map<String, String> fieldErrors) {
        return new ApiErrorResponse(status, error, message, fieldErrors, LocalDateTime.now());
    }
}
