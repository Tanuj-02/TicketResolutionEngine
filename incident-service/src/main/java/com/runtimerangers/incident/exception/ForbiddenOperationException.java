package com.runtimerangers.incident.exception;

/**
 * Thrown when an authenticated user attempts an operation or resource access they are not permitted to perform.
 */
public class ForbiddenOperationException extends RuntimeException {

    public ForbiddenOperationException(String message) {
        super(message);
    }

    public ForbiddenOperationException(String message, Throwable cause) {
        super(message, cause);
    }
}
