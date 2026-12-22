package com.runtimerangers.incident.exception;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class CustomExceptionsTest {

    @Test
    void resourceNotFoundExceptionPreservesMessageAndCause() {
        Throwable cause = new IllegalStateException("missing");
        ResourceNotFoundException ex = new ResourceNotFoundException("Incident not found", cause);

        assertThat(ex).isInstanceOf(RuntimeException.class);
        assertThat(ex.getMessage()).isEqualTo("Incident not found");
        assertThat(ex.getCause()).isSameAs(cause);
    }

    @Test
    void forbiddenOperationExceptionPreservesMessage() {
        ForbiddenOperationException ex = new ForbiddenOperationException("Access denied");

        assertThat(ex).isInstanceOf(RuntimeException.class);
        assertThat(ex.getMessage()).isEqualTo("Access denied");
    }

    @Test
    void invalidRequestExceptionPreservesMessageAndCause() {
        Throwable cause = new IllegalArgumentException("bad state");
        InvalidRequestException ex = new InvalidRequestException("Invalid lifecycle transition", cause);

        assertThat(ex).isInstanceOf(RuntimeException.class);
        assertThat(ex.getMessage()).isEqualTo("Invalid lifecycle transition");
        assertThat(ex.getCause()).isSameAs(cause);
    }

    @Test
    void resourceConflictExceptionPreservesMessageAndCause() {
        Throwable cause = new RuntimeException("stale version");
        ResourceConflictException ex = new ResourceConflictException("Concurrent modification detected", cause);

        assertThat(ex).isInstanceOf(RuntimeException.class);
        assertThat(ex.getMessage()).isEqualTo("Concurrent modification detected");
        assertThat(ex.getCause()).isSameAs(cause);
    }
}
