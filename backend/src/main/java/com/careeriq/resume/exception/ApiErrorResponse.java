package com.careeriq.resume.exception;

import java.time.Instant;
import java.util.Map;

public record ApiErrorResponse(
        int status,
        String error,
        String message,
        Map<String, String> validationErrors,
        Instant timestamp
) {
    public static ApiErrorResponse of(int status, String error, String message) {
        return new ApiErrorResponse(status, error, message, null, Instant.now());
    }

    public static ApiErrorResponse withValidation(int status, String error, String message, Map<String, String> validationErrors) {
        return new ApiErrorResponse(status, error, message, validationErrors, Instant.now());
    }
}
