package com.nectar.alarm.common;

import java.time.Instant;

/**
 * Standard JSON error envelope returned for all failed HTTP requests.
 */
public record ApiErrorResponse(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path
) {
}
