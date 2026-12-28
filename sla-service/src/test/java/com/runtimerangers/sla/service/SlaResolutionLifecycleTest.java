package com.runtimerangers.sla.service;

import com.runtimerangers.sla.entity.SlaStatus;
import com.runtimerangers.sla.entity.TicketDeadline;
import com.runtimerangers.sla.event.TicketResolvedEvent;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SlaResolutionLifecycleTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-27T07:00:00Z");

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
    void processTicketResolved_atExactDueAtIsOnTime() {
        UUID eventId = UUID.randomUUID();
        Instant dueAt = Instant.parse("2026-12-27T06:30:00Z");
        TicketDeadline deadline = existingOpenDeadline(42L, dueAt);

        when(processedEvents.existsById(eventId.toString())).thenReturn(false);
        when(db.update(anyString(), eq(eventId.toString()), eq("TICKET_RESOLVED"), eq(42L), any())).thenReturn(1);
        when(db.update(anyString(), eq(42L), eq(SlaStatus.PENDING_CREATION.name()))).thenReturn(0);
        when(ticketDeadlines.findByIdForUpdate(42L)).thenReturn(Optional.of(deadline));

        service.processTicketResolved(new TicketResolvedEvent(eventId, 42L, dueAt));

        assertEquals(dueAt, deadline.getResolvedAt());
        assertEquals(SlaStatus.RESOLVED_ON_TIME, deadline.getSlaStatus());
        verify(ticketDeadlines).save(deadline);
    }

    @Test
    void processTicketResolved_afterDueAtIsLate() {
        UUID eventId = UUID.randomUUID();
        Instant dueAt = Instant.parse("2026-12-27T06:30:00Z");
        Instant resolvedAt = Instant.parse("2026-12-27T06:30:01Z");
        TicketDeadline deadline = existingOpenDeadline(42L, dueAt);

        when(processedEvents.existsById(eventId.toString())).thenReturn(false);
        when(db.update(anyString(), eq(eventId.toString()), eq("TICKET_RESOLVED"), eq(42L), any())).thenReturn(1);
        when(db.update(anyString(), eq(42L), eq(SlaStatus.PENDING_CREATION.name()))).thenReturn(0);
        when(ticketDeadlines.findByIdForUpdate(42L)).thenReturn(Optional.of(deadline));

        service.processTicketResolved(new TicketResolvedEvent(eventId, 42L, resolvedAt));

        assertEquals(resolvedAt, deadline.getResolvedAt());
        assertEquals(SlaStatus.RESOLVED_LATE, deadline.getSlaStatus());
        verify(ticketDeadlines).save(deadline);
    }

    @Test
    void processTicketResolved_ignoresDuplicateEventId() {
        UUID eventId = UUID.randomUUID();
        when(processedEvents.existsById(eventId.toString())).thenReturn(true);

        service.processTicketResolved(new TicketResolvedEvent(eventId, 42L, Instant.parse("2026-12-27T06:20:00Z")));

        verifyNoInteractions(ticketDeadlines);
    }

    @Test
    void processTicketResolved_preservesOriginalResolvedAtWhenAlreadyResolved() {
        UUID secondEventId = UUID.randomUUID();
        Instant originalResolved = Instant.parse("2026-12-27T06:15:00Z");
        TicketDeadline deadline = existingOpenDeadline(42L, Instant.parse("2026-12-27T06:30:00Z"));
        deadline.setResolvedAt(originalResolved);
        deadline.setSlaStatus(SlaStatus.RESOLVED_ON_TIME);

        when(processedEvents.existsById(secondEventId.toString())).thenReturn(false);
        when(db.update(anyString(), eq(secondEventId.toString()), eq("TICKET_RESOLVED"), eq(42L), any())).thenReturn(1);
        when(db.update(anyString(), eq(42L), eq(SlaStatus.PENDING_CREATION.name()))).thenReturn(0);
        when(ticketDeadlines.findByIdForUpdate(42L)).thenReturn(Optional.of(deadline));

        service.processTicketResolved(
                new TicketResolvedEvent(secondEventId, 42L, Instant.parse("2026-12-27T06:50:00Z"))
        );

        assertEquals(originalResolved, deadline.getResolvedAt());
        assertEquals(SlaStatus.RESOLVED_ON_TIME, deadline.getSlaStatus());
        verify(ticketDeadlines, never()).save(any());
    }

    private TicketDeadline existingOpenDeadline(long ticketId, Instant dueAt) {
        TicketDeadline d = new TicketDeadline();
        d.setTicketId(ticketId);
        d.setPriority("HIGH");
        d.setTargetMinutes(120);
        d.setWarningLeadMinutes(30);
        d.setCreatedAt(dueAt.minusSeconds(7200));
        d.setWarnAt(dueAt.minusSeconds(1800));
        d.setDueAt(dueAt);
        d.setSlaStatus(SlaStatus.ON_TRACK);
        return d;
    }
}
