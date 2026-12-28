package com.runtimerangers.sla.service;

import com.runtimerangers.sla.entity.SlaPolicy;
import com.runtimerangers.sla.entity.SlaStatus;
import com.runtimerangers.sla.entity.TicketDeadline;
import com.runtimerangers.sla.event.TicketCreatedEvent;
import com.runtimerangers.sla.repository.ProcessedSlaEventRepository;
import com.runtimerangers.sla.repository.SlaPolicyRepository;
import com.runtimerangers.sla.repository.TicketDeadlineRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SlaCreationIdempotencyTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-27T05:00:00Z");

    @Mock
    private JdbcTemplate db;

    @Mock
    private SlaPolicyRepository policies;

    @Mock
    private TicketDeadlineRepository ticketDeadlines;

    @Mock
    private ProcessedSlaEventRepository processedEvents;

    private SlaLifecycleService service;

    @BeforeEach
    void setUp() {
        service = new SlaLifecycleService(
                db,
                policies,
                ticketDeadlines,
                processedEvents,
                Clock.fixed(FIXED_NOW, ZoneOffset.UTC)
        );
    }

    @Test
    void processTicketCreated_createsOneSlaRecordWithPolicyDeadlines() {
        UUID eventId = UUID.fromString("40b50bd5-d139-489f-ad30-83c95ee1af44");
        Instant createdAt = Instant.parse("2026-12-27T04:30:00Z");
        TicketCreatedEvent event = new TicketCreatedEvent(eventId, 42L, 5L, "HIGH", createdAt);

        SlaPolicy policy = mock(SlaPolicy.class);
        when(policy.getTargetMinutes()).thenReturn(120);
        when(policy.getWarningLeadMinutes()).thenReturn(30);

        TicketDeadline deadline = new TicketDeadline();
        deadline.setTicketId(42L);

        when(processedEvents.existsById(eventId.toString())).thenReturn(false);
        when(db.update(anyString(), eq(eventId.toString()), eq("TICKET_CREATED"), eq(42L), any())).thenReturn(1);
        when(policies.findById("HIGH")).thenReturn(Optional.of(policy));
        when(db.update(anyString(), eq(42L), eq(SlaStatus.ON_TRACK.name()))).thenReturn(1);
        when(ticketDeadlines.findByIdForUpdate(42L)).thenReturn(Optional.of(deadline));

        service.processTicketCreated(event);

        assertEquals("HIGH", deadline.getPriority());
        assertEquals(120, deadline.getTargetMinutes());
        assertEquals(30, deadline.getWarningLeadMinutes());
        assertEquals(createdAt, deadline.getCreatedAt());
        assertEquals(Instant.parse("2026-12-27T06:00:00Z"), deadline.getWarnAt());
        assertEquals(Instant.parse("2026-12-27T06:30:00Z"), deadline.getDueAt());
        assertEquals(SlaStatus.ON_TRACK, deadline.getSlaStatus());
        verify(ticketDeadlines).save(deadline);
    }

    @Test
    void processTicketCreated_ignoresDuplicateEventId() {
        UUID eventId = UUID.fromString("40b50bd5-d139-489f-ad30-83c95ee1af44");
        TicketCreatedEvent event = new TicketCreatedEvent(
                eventId, 42L, 5L, "HIGH", Instant.parse("2026-12-27T04:30:00Z")
        );

        when(processedEvents.existsById(eventId.toString())).thenReturn(true);

        service.processTicketCreated(event);

        verifyNoInteractions(policies, ticketDeadlines);
    }

    @Test
    void processTicketCreated_preservesOriginalDeadlinesWhenTicketAlreadyHasCreatedAt() {
        UUID secondEventId = UUID.randomUUID();
        Instant originalCreated = Instant.parse("2026-12-27T04:30:00Z");
        Instant originalWarn = Instant.parse("2026-12-27T06:00:00Z");
        Instant originalDue = Instant.parse("2026-12-27T06:30:00Z");

        TicketDeadline existing = new TicketDeadline();
        existing.setTicketId(42L);
        existing.setPriority("HIGH");
        existing.setTargetMinutes(120);
        existing.setWarningLeadMinutes(30);
        existing.setCreatedAt(originalCreated);
        existing.setWarnAt(originalWarn);
        existing.setDueAt(originalDue);
        existing.setSlaStatus(SlaStatus.ON_TRACK);

        SlaPolicy changedPolicy = mock(SlaPolicy.class);

        TicketCreatedEvent duplicateForSameTicket = new TicketCreatedEvent(
                secondEventId, 42L, 5L, "CRITICAL", Instant.parse("2026-12-27T05:00:00Z")
        );

        when(processedEvents.existsById(secondEventId.toString())).thenReturn(false);
        when(db.update(anyString(), eq(secondEventId.toString()), eq("TICKET_CREATED"), eq(42L), any())).thenReturn(1);
        when(policies.findById("CRITICAL")).thenReturn(Optional.of(changedPolicy));
        when(db.update(anyString(), eq(42L), eq(SlaStatus.ON_TRACK.name()))).thenReturn(0);
        when(ticketDeadlines.findByIdForUpdate(42L)).thenReturn(Optional.of(existing));

        service.processTicketCreated(duplicateForSameTicket);

        assertEquals("HIGH", existing.getPriority());
        assertEquals(originalCreated, existing.getCreatedAt());
        assertEquals(originalWarn, existing.getWarnAt());
        assertEquals(originalDue, existing.getDueAt());
        verify(ticketDeadlines, never()).save(any());
    }
}
