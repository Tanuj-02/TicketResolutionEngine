package com.runtimerangers.sla.event;

import java.time.Instant;
import java.util.UUID;

/**
 * Shared Kafka event contract published by Ticket Service on topic "ticket.resolved".
 */
public record TicketResolvedEvent(
        UUID eventId,
        long ticketId,
        Instant resolvedAt
) {
}
