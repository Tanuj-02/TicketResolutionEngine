package com.runtimerangers.ticketresolutionengine.event;

import java.time.Instant;
import java.util.UUID;

/** Exact JSON contract published by routing-service on routing.decided. */
public record RoutingDecided(
        UUID eventId,
        long ticketId,
        RoutingOutcome outcome,
        Long selectedAgentId,
        Instant decidedAt,
        Integer selectedCapacity
) {
    public RoutingDecided {
        if (eventId == null
                || ticketId <= 0
                || outcome == null
                || decidedAt == null
                || ((outcome == RoutingOutcome.SELECTED) != (selectedAgentId != null))
                || (selectedAgentId != null && selectedAgentId <= 0)
                || (selectedCapacity != null && (outcome != RoutingOutcome.SELECTED || selectedCapacity <= 0))) {
            throw new IllegalArgumentException("Invalid routing.decided payload");
        }
    }

    // Older Kafka messages do not include selectedCapacity.
    public RoutingDecided(UUID eventId, long ticketId, RoutingOutcome outcome,
                          Long selectedAgentId, Instant decidedAt) {
        this(eventId, ticketId, outcome, selectedAgentId, decidedAt, null);
    }
}
