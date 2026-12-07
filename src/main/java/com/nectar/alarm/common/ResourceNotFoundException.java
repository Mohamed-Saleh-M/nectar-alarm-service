package com.nectar.alarm.common;

/**
 * Thrown when a requested asset, technician, alarm, or work order does not exist.
 * Mapped to HTTP 404 Not Found.
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
