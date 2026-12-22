package com.runtimerangers.incident.exception;

/**
 * Thrown when an operation conflicts with the current resource state or fails due to concurrent modification.
 */
public class ResourceConflictException extends RuntimeException {

    public ResourceConflictException(String message) {
        super(message);
    }

    public ResourceConflictException(String message, Throwable cause) {
        super(message, cause);
    }
}
