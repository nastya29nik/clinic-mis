package com.clinic.mis.exception;

import java.time.OffsetDateTime;
import java.util.Map;

public record ApiError(
        OffsetDateTime timestamp,
        int status,
        String error,
        String message,
        Map<String, String> validationErrors
) {
    public ApiError(int status, String error, String message) {
        this(OffsetDateTime.now(), status, error, message, null);
    }
}
