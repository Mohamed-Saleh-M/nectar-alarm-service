package com.nectar.alarm.common;

/**
 * Thrown when an incoming device payload, query parameter, or request body fails validation.
 * Mapped to HTTP 400 Bad Request.
 */
public class InvalidPayloadException extends RuntimeException {

    public InvalidPayloadException(String message) {
        super(message);
    }

    public InvalidPayloadException(String message, Throwable cause) {
        super(message, cause);
    }
}
