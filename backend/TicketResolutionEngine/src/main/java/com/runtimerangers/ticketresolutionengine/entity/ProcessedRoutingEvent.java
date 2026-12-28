package com.runtimerangers.ticketresolutionengine.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

/**
 * Idempotency record for routing.decided messages.
 * eventId is the primary key so the same routing decision cannot be applied twice.
 */
@Entity
@Table(name = "processed_routing_events")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProcessedRoutingEvent {

    @Id
    @Column(name = "event_id", nullable = false, updatable = false)
    private UUID eventId;

    @Column(name = "ticket_id", nullable = false)
    private Long ticketId;

    @Column(name = "routing_outcome", nullable = false, length = 40)
    private String routingOutcome;

    @Column(name = "processing_result", nullable = false, length = 60)
    private String processingResult;

    @Column(name = "processed_at", nullable = false, updatable = false)
    private Instant processedAt;

    public ProcessedRoutingEvent(
            UUID eventId,
            Long ticketId,
            String routingOutcome,
            String processingResult
    ) {
        if (eventId == null || ticketId == null || ticketId <= 0) {
            throw new IllegalArgumentException("eventId and positive ticketId are required");
        }
        this.eventId = eventId;
        this.ticketId = ticketId;
        this.routingOutcome = routingOutcome;
        this.processingResult = processingResult;
        this.processedAt = Instant.now();
    }
}
