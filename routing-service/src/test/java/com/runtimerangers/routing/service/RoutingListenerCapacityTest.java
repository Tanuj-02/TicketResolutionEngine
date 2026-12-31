package com.runtimerangers.routing.service;

import com.runtimerangers.routing.config.KafkaTopics;
import com.runtimerangers.routing.entity.RoutingAttempt;
import com.runtimerangers.routing.entity.RoutingOutcome;
import com.runtimerangers.routing.event.RoutingDecided;
import com.runtimerangers.routing.event.TicketCreated;
import com.runtimerangers.routing.repository.RoutingAttemptRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RoutingListenerCapacityTest {

    @Mock ObjectMapper json;
    @Mock AgentSelection selection;
    @Mock RoutingAttemptRepository attempts;
    @Mock KafkaTemplate<String, String> kafka;

    private final UUID eventId = UUID.randomUUID();
    private final Instant now = Instant.parse("2026-12-31T10:00:00Z");
    private final TicketCreated ticket = new TicketCreated(eventId, 42, 2, "MEDIUM", now);

    @Test
    void savesCapacityAndReplaysSameDecisionWithoutSelectingAgain() throws Exception {
        var listener = new RoutingListener(json, selection, attempts, kafka);
        when(json.readValue("ticket", TicketCreated.class)).thenReturn(ticket);
        when(selection.select(ticket)).thenReturn(
                new RoutingDecided(eventId, 42, RoutingOutcome.SELECTED, 7L, now, 3));
        var stored = new AtomicReference<RoutingAttempt>();
        when(attempts.findById(eventId.toString())).thenAnswer(call -> Optional.ofNullable(stored.get()));
        when(attempts.saveAndFlush(any())).thenAnswer(call -> {
            RoutingAttempt attempt = call.getArgument(0);
            stored.set(attempt);
            return attempt;
        });
        when(json.writeValueAsString(any())).thenReturn("{}");
        when(kafka.send(KafkaTopics.DECIDED, "42", "{}"))
                .thenReturn(CompletableFuture.completedFuture(null));

        listener.route("ticket");
        listener.route("ticket");

        var saved = ArgumentCaptor.forClass(RoutingAttempt.class);
        verify(attempts).saveAndFlush(saved.capture());
        assertEquals(3, saved.getValue().getSelectedCapacity());
        verify(selection).select(ticket);

        var published = ArgumentCaptor.forClass(RoutingDecided.class);
        verify(json, times(2)).writeValueAsString(published.capture());
        assertEquals(3, published.getAllValues().get(0).selectedCapacity());
        assertEquals(3, published.getAllValues().get(1).selectedCapacity());
    }

    @Test
    void legacyStoredDecisionReplaysWithoutCapacity() throws Exception {
        var old = new RoutingAttempt();
        old.setEventId(eventId.toString());
        old.setTicketId(42L);
        old.setOutcome(RoutingOutcome.SELECTED);
        old.setSelectedAgentId(7L);
        old.setDecidedAt(now);
        when(json.readValue("ticket", TicketCreated.class)).thenReturn(ticket);
        when(attempts.findById(eventId.toString())).thenReturn(Optional.of(old));
        when(json.writeValueAsString(any())).thenReturn("{}");
        when(kafka.send(KafkaTopics.DECIDED, "42", "{}"))
                .thenReturn(CompletableFuture.completedFuture(null));

        new RoutingListener(json, selection, attempts, kafka).route("ticket");

        var published = ArgumentCaptor.forClass(RoutingDecided.class);
        verify(json).writeValueAsString(published.capture());
        assertNull(published.getValue().selectedCapacity());
        verifyNoInteractions(selection);
    }

    @Test
    void newSelectedDecisionWithoutCapacityIsNotSavedOrPublished() throws Exception {
        when(json.readValue("ticket", TicketCreated.class)).thenReturn(ticket);
        when(attempts.findById(eventId.toString())).thenReturn(Optional.empty());
        when(selection.select(ticket)).thenReturn(
                new RoutingDecided(eventId, 42, RoutingOutcome.SELECTED, 7L, now));

        assertThrows(IllegalArgumentException.class,
                () -> new RoutingListener(json, selection, attempts, kafka).route("ticket"));

        verify(attempts, never()).saveAndFlush(any());
        verifyNoInteractions(kafka);
    }
}
