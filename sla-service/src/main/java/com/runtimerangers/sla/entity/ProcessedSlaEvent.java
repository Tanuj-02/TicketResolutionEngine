package com.runtimerangers.sla.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "sla_processed_events")
public class ProcessedSlaEvent {

    @Id
    @Column(name = "event_id", length = 36, nullable = false)
    private String eventId;

    @Column(name = "event_type", length = 40, nullable = false)
    private String eventType;

    @Column(name = "ticket_id", nullable = false)
    private Long ticketId;

    @Column(name = "processed_at", nullable = false, columnDefinition = "datetime(6)")
    private Instant processedAt;

    public ProcessedSlaEvent(String eventId, String eventType, Long ticketId, Instant processedAt) {
        this.eventId = eventId;
        this.eventType = eventType;
        this.ticketId = ticketId;
        this.processedAt = processedAt;
    }
}
