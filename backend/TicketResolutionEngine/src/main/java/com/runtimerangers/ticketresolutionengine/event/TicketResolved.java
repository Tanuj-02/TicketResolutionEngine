package com.runtimerangers.ticketresolutionengine.event;

import java.time.Instant;
import java.util.UUID;

public record TicketResolved(
        UUID eventId,
        long ticketId,
        Instant resolvedAt
) {}
