package com.runtimerangers.sla.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class DeadlineBoundaryTest {

    @Test
    void exactDeadlineMustNotBeConsideredBreached() {
        Instant now = Instant.parse("2026-12-28T10:00:00Z");
        Instant dueAt = Instant.parse("2026-12-28T10:00:00Z");

        assertFalse(now.isAfter(dueAt));
    }

    @Test
    void deadlineMustBeBreachedAfterDueTime() {
        Instant now = Instant.parse("2026-12-28T10:00:01Z");
        Instant dueAt = Instant.parse("2026-12-28T10:00:00Z");

        assertTrue(now.isAfter(dueAt));
    }

    @Test
    void resolutionExactlyAtDeadlineMustBeOnTime() {
        Instant resolvedAt = Instant.parse("2026-12-28T10:00:00Z");
        Instant dueAt = Instant.parse("2026-12-28T10:00:00Z");

        assertFalse(resolvedAt.isAfter(dueAt));
    }
}
