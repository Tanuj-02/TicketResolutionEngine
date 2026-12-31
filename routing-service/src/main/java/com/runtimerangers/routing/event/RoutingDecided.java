package com.runtimerangers.routing.event;

import com.runtimerangers.routing.entity.RoutingOutcome;
import java.time.Instant;
import java.util.UUID;

public record RoutingDecided(UUID eventId, long ticketId, RoutingOutcome outcome, Long selectedAgentId,
                             Instant decidedAt, Integer selectedCapacity) {
    public RoutingDecided {
        if (eventId == null || ticketId <= 0 || outcome == null || decidedAt == null
                || (outcome == RoutingOutcome.SELECTED) != (selectedAgentId != null)
                || (selectedAgentId != null && selectedAgentId <= 0)
                || (selectedCapacity != null && (outcome != RoutingOutcome.SELECTED || selectedCapacity <= 0))) {
            throw new IllegalArgumentException("Invalid routing.decided payload");
        }
    }

    // Events published before the capacity contract did not contain this field.
    public RoutingDecided(UUID eventId, long ticketId, RoutingOutcome outcome, Long selectedAgentId,
                          Instant decidedAt) {
        this(eventId, ticketId, outcome, selectedAgentId, decidedAt, null);
    }
}
