package com.runtimerangers.ticketresolutionengine.event;

import java.time.Instant;
import java.util.UUID;

public record TicketCreated(
        UUID eventId,
        long ticketId,
        long categoryId,
        String priority,
        Instant createdAt
) {}