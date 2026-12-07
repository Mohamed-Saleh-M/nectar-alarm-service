package com.nectar.alarm.common;

/**
 * Thrown when an operation violates a domain lifecycle rule (e.g., invalid work order transition).
 * Mapped to HTTP 409 Conflict.
 */
public class InvalidStateTransitionException extends RuntimeException {

    public InvalidStateTransitionException(String message) {
        super(message);
    }
}
