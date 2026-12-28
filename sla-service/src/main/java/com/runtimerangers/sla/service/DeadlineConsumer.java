package com.runtimerangers.sla.service;

import com.runtimerangers.sla.event.TicketCreatedEvent;
import com.runtimerangers.sla.event.TicketResolvedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DeadlineConsumer {

    private final ObjectMapper json;
    private final SlaLifecycleService slaLifecycleService;

    @KafkaListener(
            topics = "${app.kafka.topics.ticket-created:ticket.created}",
            groupId = "${spring.kafka.consumer.group-id:sla-service-v1}"
    )
    public void created(String payload) {
        TicketCreatedEvent event = json.readValue(payload, TicketCreatedEvent.class);
        validateCreated(event);
        slaLifecycleService.processTicketCreated(event);
    }

    @KafkaListener(
            topics = "${app.kafka.topics.ticket-resolved:ticket.resolved}",
            groupId = "${spring.kafka.consumer.group-id:sla-service-v1}"
    )
    public void resolved(String payload) {
        TicketResolvedEvent event = json.readValue(payload, TicketResolvedEvent.class);
        validateResolved(event);
        slaLifecycleService.processTicketResolved(event);
    }

    private void validateCreated(TicketCreatedEvent event) {
        if (event == null) {
            throw new IllegalArgumentException("ticket.created event is required");
        }
        validateCommon(event.eventId(), event.ticketId(), event.createdAt());
        if (event.categoryId() <= 0) {
            throw new IllegalArgumentException("Ticket categoryId must be positive");
        }
        if (event.priority() == null || event.priority().isBlank()) {
            throw new IllegalArgumentException("Ticket priority is required");
        }
    }

    private void validateResolved(TicketResolvedEvent event) {
        if (event == null) {
            throw new IllegalArgumentException("ticket.resolved event is required");
        }
        validateCommon(event.eventId(), event.ticketId(), event.resolvedAt());
    }

    private void validateCommon(UUID id, long ticketId, Instant time) {
        if (id == null || ticketId <= 0 || time == null) {
            throw new IllegalArgumentException("Invalid SLA event");
        }
    }
}
