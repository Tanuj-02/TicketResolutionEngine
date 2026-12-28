package com.runtimerangers.sla.event;

import java.time.Instant;
import java.util.UUID;

/**
 * Shared Kafka event contract published by Ticket Service on topic "ticket.created".
 */
public record TicketCreatedEvent(
        UUID eventId,
        long ticketId,
        long categoryId,
        String priority,
        Instant createdAt
) {
}
