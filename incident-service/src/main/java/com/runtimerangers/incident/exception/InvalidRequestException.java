package com.runtimerangers.incident.exception;

/**
 * Thrown when a request violates business rules, omits required business data, or requests an invalid operation.
 */
public class InvalidRequestException extends RuntimeException {

    public InvalidRequestException(String message) {
        super(message);
    }

    public InvalidRequestException(String message, Throwable cause) {
        super(message, cause);
    }
}
