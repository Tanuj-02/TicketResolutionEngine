package com.runtimerangers.routing.event;

import com.runtimerangers.routing.entity.RoutingOutcome;
import java.time.Instant;
import java.util.UUID;

public record RoutingDecided(UUID eventId, long ticketId, RoutingOutcome outcome, Long selectedAgentId, Instant decidedAt) {
    public RoutingDecided {
        if (eventId == null || ticketId <= 0 || outcome == null || decidedAt == null
                || (outcome == RoutingOutcome.SELECTED) != (selectedAgentId != null)
                || (selectedAgentId != null && selectedAgentId <= 0)) {
            throw new IllegalArgumentException("Invalid routing.decided payload");
        }
    }
}
