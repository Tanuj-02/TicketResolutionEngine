package com.runtimerangers.ticketresolutionengine.service;

import com.runtimerangers.ticketresolutionengine.entity.Ticket;
import com.runtimerangers.ticketresolutionengine.entity.outbox.OutboxEvent;
import com.runtimerangers.ticketresolutionengine.event.TicketCreated;
import com.runtimerangers.ticketresolutionengine.event.TicketResolved;
import com.runtimerangers.ticketresolutionengine.repository.OutboxEventRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.UUID;

@Service
public class TicketOutboxService {

    private final OutboxEventRepository repository;
    private final ObjectMapper objectMapper;

    @Value("${app.kafka.topics.ticket-created}")
    private String topic;

    @Value("${app.kafka.topics.ticket-resolved:ticket.resolved}")
    private String resolvedTopic;

    public TicketOutboxService(
            OutboxEventRepository repository,
            ObjectMapper objectMapper
    ) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void saveTicketCreatedEvent(Ticket ticket) {
        saveTicketCreatedWithNewEventId(ticket);
    }

    /**
     * Persists a new ticket.created routing request with a fresh eventId for an intentional admin retry.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public UUID saveTicketCreatedRetryEvent(Ticket ticket) {
        return saveTicketCreatedWithNewEventId(ticket);
    }

    private UUID saveTicketCreatedWithNewEventId(Ticket ticket) {
        UUID eventId = UUID.randomUUID();

        TicketCreated event = new TicketCreated(
                eventId,
                ticket.getId(),
                ticket.getCategory().getId(),
                ticket.getPriority().name(),
                Instant.now()
        );

        String payload;

        try {
            payload = objectMapper.writeValueAsString(event);
        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Unable to serialize ticket.created event",
                    exception
            );
        }

        OutboxEvent outboxEvent = new OutboxEvent(
                eventId,
                topic,
                ticket.getId().toString(),
                payload
        );

        repository.save(outboxEvent);
        return eventId;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void saveTicketResolvedEvent(Ticket ticket, Instant resolvedAt) {
        if (ticket == null || ticket.getId() == null || resolvedAt == null) {
            throw new IllegalArgumentException("Ticket and resolvedAt are required for ticket.resolved outbox event");
        }

        UUID eventId = UUID.randomUUID();
        TicketResolved event = new TicketResolved(
                eventId,
                ticket.getId(),
                resolvedAt
        );

        String payload;
        try {
            payload = objectMapper.writeValueAsString(event);
        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Unable to serialize ticket.resolved event",
                    exception
            );
        }

        OutboxEvent outboxEvent = new OutboxEvent(
                eventId,
                resolvedTopic,
                ticket.getId().toString(),
                payload
        );

        repository.save(outboxEvent);
    }
}
