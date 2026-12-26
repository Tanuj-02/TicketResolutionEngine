package com.runtimerangers.ticketresolutionengine.event;

import java.time.Instant;
import java.util.UUID;

public record RoutingDecided(
        UUID eventId,
        long ticketId,
        RoutingOutcome outcome,
        Long selectedAgentId,
        Instant decidedAt
) {}