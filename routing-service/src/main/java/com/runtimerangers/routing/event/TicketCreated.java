package com.runtimerangers.routing.event;

import java.time.Instant;
import java.util.UUID;

public record TicketCreated(UUID eventId, long ticketId, long categoryId, String priority, Instant createdAt) {
    public TicketCreated {
        if (eventId == null || ticketId <= 0 || categoryId <= 0 || priority == null || priority.isBlank() || createdAt == null) {
            throw new IllegalArgumentException("Invalid ticket.created payload");
        }
    }
}
