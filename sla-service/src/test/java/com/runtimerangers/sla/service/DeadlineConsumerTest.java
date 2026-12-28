package com.runtimerangers.sla.service;

import com.runtimerangers.sla.event.TicketCreatedEvent;
import com.runtimerangers.sla.event.TicketResolvedEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class DeadlineConsumerTest {

    @Mock
    private SlaLifecycleService slaLifecycleService;

    private DeadlineConsumer consumer;

    @BeforeEach
    void setUp() {
        consumer = new DeadlineConsumer(new ObjectMapper(), slaLifecycleService);
    }

    @Test
    void created_deserializesValidTicketCreatedEventAndDelegates() {
        String payload = """
                {
                  "eventId": "40b50bd5-d139-489f-ad30-83c95ee1af44",
                  "ticketId": 42,
                  "categoryId": 5,
                  "priority": "HIGH",
                  "createdAt": "2026-12-27T04:30:00Z"
                }
                """;

        consumer.created(payload);

        ArgumentCaptor<TicketCreatedEvent> captor = ArgumentCaptor.forClass(TicketCreatedEvent.class);
        verify(slaLifecycleService).processTicketCreated(captor.capture());

        TicketCreatedEvent event = captor.getValue();
        assertEquals(UUID.fromString("40b50bd5-d139-489f-ad30-83c95ee1af44"), event.eventId());
        assertEquals(42L, event.ticketId());
        assertEquals(5L, event.categoryId());
        assertEquals("HIGH", event.priority());
        assertEquals(Instant.parse("2026-12-27T04:30:00Z"), event.createdAt());
    }

    @Test
    void created_rejectsMissingPriority() {
        String payload = """
                {
                  "eventId": "40b50bd5-d139-489f-ad30-83c95ee1af44",
                  "ticketId": 42,
                  "categoryId": 5,
                  "priority": " ",
                  "createdAt": "2026-12-27T04:30:00Z"
                }
                """;

        assertThrows(IllegalArgumentException.class, () -> consumer.created(payload));
        verifyNoInteractions(slaLifecycleService);
    }

    @Test
    void resolved_deserializesValidTicketResolvedEventAndDelegates() {
        String payload = """
                {
                  "eventId": "d3f6e718-50a0-49f5-9a75-3bc2dabc1234",
                  "ticketId": 42,
                  "resolvedAt": "2026-12-27T06:20:00Z"
                }
                """;

        consumer.resolved(payload);

        ArgumentCaptor<TicketResolvedEvent> captor = ArgumentCaptor.forClass(TicketResolvedEvent.class);
        verify(slaLifecycleService).processTicketResolved(captor.capture());

        TicketResolvedEvent event = captor.getValue();
        assertEquals(UUID.fromString("d3f6e718-50a0-49f5-9a75-3bc2dabc1234"), event.eventId());
        assertEquals(42L, event.ticketId());
        assertEquals(Instant.parse("2026-12-27T06:20:00Z"), event.resolvedAt());
    }

    @Test
    void resolved_rejectsMissingResolvedAt() {
        String payload = """
                {
                  "eventId": "d3f6e718-50a0-49f5-9a75-3bc2dabc1234",
                  "ticketId": 42
                }
                """;

        assertThrows(IllegalArgumentException.class, () -> consumer.resolved(payload));
        verifyNoInteractions(slaLifecycleService);
    }
}
