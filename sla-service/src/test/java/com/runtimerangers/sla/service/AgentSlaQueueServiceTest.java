package com.runtimerangers.sla.service;

import com.runtimerangers.sla.client.TicketAccessClient.AssignedTicketRef;
import com.runtimerangers.sla.dto.response.AgentSlaQueueItemResponse;
import com.runtimerangers.sla.entity.SlaAlert;
import com.runtimerangers.sla.entity.TicketDeadline;
import com.runtimerangers.sla.repository.SlaAlertRepository;
import com.runtimerangers.sla.repository.TicketDeadlineRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AgentSlaQueueServiceTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-30T12:00:00Z");

    @Mock
    private TicketDeadlineRepository ticketDeadlineRepository;

    @Mock
    private SlaAlertRepository slaAlertRepository;

    private TicketSlaService service() {
        return new TicketSlaService(
                ticketDeadlineRepository,
                slaAlertRepository,
                Clock.fixed(FIXED_NOW, ZoneOffset.UTC)
        );
    }

    private TicketDeadline deadline(long id, String priority, String warnAt, String dueAt, String resolvedAt) {
        TicketDeadline d = new TicketDeadline();
        d.setTicketId(id);
        d.setPriority(priority);
        d.setTargetMinutes(120);
        d.setWarningLeadMinutes(30);
        d.setCreatedAt(Instant.parse("2026-12-30T09:00:00Z"));
        d.setWarnAt(warnAt != null ? Instant.parse(warnAt) : null);
        d.setDueAt(dueAt != null ? Instant.parse(dueAt) : null);
        d.setResolvedAt(resolvedAt != null ? Instant.parse(resolvedAt) : null);
        return d;
    }

    private SlaAlert alert(long ticketId, String kind, String triggeredAt) {
        SlaAlert alert = new SlaAlert();
        ReflectionTestUtils.setField(alert, "ticketId", ticketId);
        ReflectionTestUtils.setField(alert, "kind", kind);
        ReflectionTestUtils.setField(alert, "triggeredAt", Instant.parse(triggeredAt));
        return alert;
    }

    @Test
    void emptyAssignedQueueSkipsDatabaseQueries() {
        List<AgentSlaQueueItemResponse> result = service().getAgentSlaQueue(List.of());

        assertThat(result).isEmpty();
        verifyNoInteractions(ticketDeadlineRepository, slaAlertRepository);
    }

    @Test
    void batchLoadsDeadlinesAndAlertsAndHandlesMissingSlaSafely() {
        List<AssignedTicketRef> tickets = List.of(
                new AssignedTicketRef(1L, "TKT-1", "On track", "IN_PROGRESS", 7L),
                new AssignedTicketRef(2L, "TKT-2", "Due soon", "IN_PROGRESS", 7L),
                new AssignedTicketRef(3L, "TKT-3", "Breached", "IN_PROGRESS", 7L),
                new AssignedTicketRef(4L, "TKT-4", "Resolved on time", "RESOLVED", 7L),
                new AssignedTicketRef(5L, "TKT-5", "Resolved late", "RESOLVED", 7L),
                new AssignedTicketRef(6L, "TKT-6", "No SLA yet", "ASSIGNED", 7L)
        );

        when(ticketDeadlineRepository.findByTicketIdIn(List.of(1L, 2L, 3L, 4L, 5L, 6L))).thenReturn(List.of(
                deadline(1L, "LOW", "2026-12-30T15:00:00Z", "2026-12-30T16:00:00Z", null),
                deadline(2L, "HIGH", "2026-12-30T11:50:00Z", "2026-12-30T12:20:00Z", null),
                deadline(3L, "CRITICAL", "2026-12-30T11:00:00Z", "2026-12-30T11:30:00Z", null),
                deadline(4L, "MEDIUM", "2026-12-30T10:30:00Z", "2026-12-30T11:00:00Z", "2026-12-30T11:00:00Z"),
                deadline(5L, "MEDIUM", "2026-12-30T10:30:00Z", "2026-12-30T11:00:00Z", "2026-12-30T11:15:00Z")
        ));

        when(slaAlertRepository.findByTicketIdInOrderByTriggeredAtAscIdAsc(List.of(1L, 2L, 3L, 4L, 5L, 6L))).thenReturn(List.of(
                alert(2L, "WARNING", "2026-12-30T11:50:00Z"),
                alert(3L, "BREACH", "2026-12-30T11:30:00Z")
        ));

        List<AgentSlaQueueItemResponse> queue = service().getAgentSlaQueue(tickets);

        assertThat(queue).hasSize(6);
        assertThat(queue.get(0)).extracting(AgentSlaQueueItemResponse::ticketId, AgentSlaQueueItemResponse::status)
                .containsExactly(1L, "ON_TRACK");
        assertThat(queue.get(1)).extracting(AgentSlaQueueItemResponse::ticketId, AgentSlaQueueItemResponse::status)
                .containsExactly(2L, "DUE_SOON");
        assertThat(queue.get(1).alerts()).hasSize(1);
        assertThat(queue.get(2)).extracting(AgentSlaQueueItemResponse::ticketId, AgentSlaQueueItemResponse::status)
                .containsExactly(3L, "BREACHED");
        assertThat(queue.get(3)).extracting(AgentSlaQueueItemResponse::ticketId, AgentSlaQueueItemResponse::status, AgentSlaQueueItemResponse::outcome)
                .containsExactly(4L, "RESOLVED_ON_TIME", "ON_TIME");
        assertThat(queue.get(4)).extracting(AgentSlaQueueItemResponse::ticketId, AgentSlaQueueItemResponse::status, AgentSlaQueueItemResponse::outcome)
                .containsExactly(5L, "RESOLVED_LATE", "LATE");
        assertThat(queue.get(5)).extracting(AgentSlaQueueItemResponse::ticketId, AgentSlaQueueItemResponse::status, AgentSlaQueueItemResponse::dueAt)
                .containsExactly(6L, "SLA_UNAVAILABLE", null);

        // Single batch query per table (no N+1)
        verify(ticketDeadlineRepository, times(1)).findByTicketIdIn(List.of(1L, 2L, 3L, 4L, 5L, 6L));
        verify(slaAlertRepository, times(1)).findByTicketIdInOrderByTriggeredAtAscIdAsc(List.of(1L, 2L, 3L, 4L, 5L, 6L));
    }
}
