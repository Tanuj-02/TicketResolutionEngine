
package com.runtimerangers.routing.service;

import com.runtimerangers.routing.config.KafkaTopics;
import com.runtimerangers.routing.entity.RoutingAttempt;
import com.runtimerangers.routing.entity.RoutingOutcome;
import com.runtimerangers.routing.event.RoutingDecided;
import com.runtimerangers.routing.event.TicketCreated;
import com.runtimerangers.routing.repository.RoutingAttemptRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RoutingListenerTest {

    @Mock
    private ObjectMapper json;

    @Mock
    private AgentSelection selection;

    @Mock
    private RoutingAttemptRepository attempts;

    @Mock
    private KafkaTemplate<String, String> kafka;

    @InjectMocks
    private RoutingListener listener;

    private TicketCreated ticket;

    @BeforeEach
    void setUp() {
        ticket = new TicketCreated(
                UUID.randomUUID(),
                100L,
                10L,
                "HIGH",
                Instant.parse("2026-12-31T10:00:00Z")
        );
    }

    @Test
    void shouldPublishSelectedDecisionWhenAgentIsSelected() throws Exception {
        String payload = "{\"event\":\"ticket-created\"}";
        String decisionJson = "{\"outcome\":\"SELECTED\"}";

        RoutingDecided decision = new RoutingDecided(
                ticket.eventId(),
                ticket.ticketId(),
                RoutingOutcome.SELECTED,
                5L,
                Instant.parse("2026-12-31T10:01:00Z"),
                3
        );

        when(json.readValue(payload, TicketCreated.class)).thenReturn(ticket);
        when(attempts.findById(ticket.eventId().toString()))
                .thenReturn(Optional.empty());
        when(selection.select(ticket)).thenReturn(decision);
        when(attempts.saveAndFlush(any(RoutingAttempt.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(json.writeValueAsString(any(RoutingDecided.class)))
                .thenReturn(decisionJson);
        when(kafka.send(KafkaTopics.DECIDED,
                Long.toString(ticket.ticketId()), decisionJson))
                .thenReturn(CompletableFuture.completedFuture(null));

        listener.route(payload);

        verify(selection).select(ticket);
        ArgumentCaptor<RoutingAttempt> saved = ArgumentCaptor.forClass(RoutingAttempt.class);
        verify(attempts).saveAndFlush(saved.capture());
        assertEquals(3, saved.getValue().getSelectedCapacity());
        verify(kafka).send(
                KafkaTopics.DECIDED,
                "100",
                decisionJson
        );
    }

    @Test
    void shouldPublishFailureDecisionWhenNoAgentIsAvailable() throws Exception {
        String payload = "{\"event\":\"ticket-created\"}";
        String decisionJson = "{\"outcome\":\"AT_CAPACITY\"}";

        RoutingDecided decision = new RoutingDecided(
                ticket.eventId(),
                ticket.ticketId(),
                RoutingOutcome.AT_CAPACITY,
                null,
                Instant.parse("2026-12-31T10:01:00Z")
        );

        when(json.readValue(payload, TicketCreated.class)).thenReturn(ticket);
        when(attempts.findById(ticket.eventId().toString()))
                .thenReturn(Optional.empty());
        when(selection.select(ticket)).thenReturn(decision);
        when(attempts.saveAndFlush(any(RoutingAttempt.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(json.writeValueAsString(any(RoutingDecided.class)))
                .thenReturn(decisionJson);
        when(kafka.send(KafkaTopics.DECIDED,
                "100", decisionJson))
                .thenReturn(CompletableFuture.completedFuture(null));

        listener.route(payload);

        verify(selection).select(ticket);
        verify(kafka).send(KafkaTopics.DECIDED, "100", decisionJson);
    }

    @Test
    void shouldReuseExistingDecisionForDuplicateEvent() throws Exception {
        String payload = "{\"event\":\"ticket-created\"}";
        String decisionJson = "{\"outcome\":\"SELECTED\"}";

        RoutingAttempt existing = new RoutingAttempt();
        existing.setEventId(ticket.eventId().toString());
        existing.setTicketId(ticket.ticketId());
        existing.setOutcome(RoutingOutcome.SELECTED);
        existing.setSelectedAgentId(5L);
        existing.setDecidedAt(Instant.parse("2026-12-31T10:01:00Z"));

        when(json.readValue(payload, TicketCreated.class)).thenReturn(ticket);
        when(attempts.findById(ticket.eventId().toString()))
                .thenReturn(Optional.of(existing));
        when(json.writeValueAsString(any(RoutingDecided.class)))
                .thenReturn(decisionJson);
        when(kafka.send(KafkaTopics.DECIDED, "100", decisionJson))
                .thenReturn(CompletableFuture.completedFuture(null));

        listener.route(payload);

        verify(selection, never()).select(any());
        verify(attempts, never()).saveAndFlush(any());
        verify(kafka).send(KafkaTopics.DECIDED, "100", decisionJson);
    }

    @Test
    void shouldRejectEventIdReusedForAnotherTicket() throws Exception {
        String payload = "{\"event\":\"ticket-created\"}";

        RoutingAttempt existing = new RoutingAttempt();
        existing.setEventId(ticket.eventId().toString());
        existing.setTicketId(200L);
        existing.setOutcome(RoutingOutcome.SELECTED);
        existing.setSelectedAgentId(5L);
        existing.setDecidedAt(Instant.parse("2026-12-31T10:01:00Z"));

        when(json.readValue(payload, TicketCreated.class)).thenReturn(ticket);
        when(attempts.findById(ticket.eventId().toString()))
                .thenReturn(Optional.of(existing));

        assertThrows(
                IllegalArgumentException.class,
                () -> listener.route(payload)
        );

        verifyNoInteractions(kafka);
        verify(selection, never()).select(any());
    }
}
