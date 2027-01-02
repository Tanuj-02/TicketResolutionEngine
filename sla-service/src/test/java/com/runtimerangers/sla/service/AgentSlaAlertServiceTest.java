package com.runtimerangers.sla.service;

import com.runtimerangers.sla.client.TicketAccessClient.AssignedTicketRef;
import com.runtimerangers.sla.dto.response.AgentSlaAlertPageResponse;
import com.runtimerangers.sla.dto.response.AgentSlaAlertType;
import com.runtimerangers.sla.entity.SlaAlert;
import com.runtimerangers.sla.entity.TicketDeadline;
import com.runtimerangers.sla.repository.SlaAlertRepository;
import com.runtimerangers.sla.repository.TicketDeadlineRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AgentSlaAlertServiceTest {

    private static final Instant FIXED_NOW = Instant.parse("2027-01-02T12:00:00Z");

    @Mock
    private TicketDeadlineRepository ticketDeadlineRepository;

    @Mock
    private SlaAlertRepository slaAlertRepository;

    private AgentSlaAlertService service() {
        Clock clock = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
        TicketSlaService slaService = new TicketSlaService(ticketDeadlineRepository, slaAlertRepository, clock);
        return new AgentSlaAlertService(ticketDeadlineRepository, slaAlertRepository, slaService, clock);
    }

    private TicketDeadline deadline(long id, String priority, String warnAt, String dueAt, String resolvedAt) {
        TicketDeadline d = new TicketDeadline();
        d.setTicketId(id);
        d.setPriority(priority);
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
    void emptyAssignedListSkipsDatabaseQueries() {
        AgentSlaAlertPageResponse page = service().getAlerts(List.of());

        assertThat(page.content()).isEmpty();
        assertThat(page.totalElements()).isZero();
        assertThat(page.totalPages()).isZero();
        assertThat(page.summary().warningCount()).isZero();
        assertThat(page.summary().breachCount()).isZero();
        assertThat(page.summary().totalActive()).isZero();
        verifyNoInteractions(ticketDeadlineRepository, slaAlertRepository);
    }

    @Test
    void mapsWarningAndBreachAlertsInBatchWithoutNPlusOne() {
        AssignedTicketRef breachTicket = new AssignedTicketRef(10L, "TKT-10", "Outage", "IN_PROGRESS", 7L);
        AssignedTicketRef warningTicket = new AssignedTicketRef(20L, "TKT-20", "Latency", "IN_PROGRESS", 7L);

        TicketDeadline breachDeadline = deadline(10L, "CRITICAL", "2027-01-02T11:20:00Z", "2027-01-02T11:30:00Z", null);
        TicketDeadline warningDeadline = deadline(20L, "HIGH", "2027-01-02T11:45:00Z", "2027-01-02T12:15:00Z", null);

        when(ticketDeadlineRepository.findAgentAlertDeadlines(
                eq(Set.of(10L, 20L)), any(), eq(FIXED_NOW), isNull(), isNull(), eq(false), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(breachDeadline, warningDeadline)));

        when(slaAlertRepository.findByTicketIdInOrderByTriggeredAtAscIdAsc(List.of(10L, 20L)))
                .thenReturn(List.of(
                        alert(10L, "WARNING", "2027-01-02T11:20:00Z"),
                        alert(10L, "BREACH", "2027-01-02T11:30:00Z"),
                        alert(20L, "WARNING", "2027-01-02T11:45:00Z")
                ));

        when(ticketDeadlineRepository.countAgentWarningAlerts(any(), any(), eq(FIXED_NOW), isNull(), anyBoolean()))
                .thenReturn(1L);
        when(ticketDeadlineRepository.countAgentBreachAlerts(any(), any(), eq(FIXED_NOW), isNull(), anyBoolean()))
                .thenReturn(1L);
        when(ticketDeadlineRepository.countAgentActiveAlerts(any(), any(), eq(FIXED_NOW), isNull()))
                .thenReturn(2L);

        AgentSlaAlertPageResponse page = service().getAlerts(List.of(breachTicket, warningTicket));

        assertThat(page.content()).hasSize(2);
        assertThat(page.content().get(0).alertType()).isEqualTo(AgentSlaAlertType.BREACH);
        assertThat(page.content().get(0).active()).isTrue();
        assertThat(page.content().get(0).slaStatus()).isEqualTo("BREACHED");
        assertThat(page.content().get(0).triggeredAt()).isEqualTo(Instant.parse("2027-01-02T11:30:00Z"));
        assertThat(page.content().get(1).alertType()).isEqualTo(AgentSlaAlertType.WARNING);
        assertThat(page.content().get(1).active()).isTrue();
        assertThat(page.content().get(1).slaStatus()).isEqualTo("DUE_SOON");
        assertThat(page.summary().warningCount()).isEqualTo(1L);
        assertThat(page.summary().breachCount()).isEqualTo(1L);
        assertThat(page.summary().totalActive()).isEqualTo(2L);

        // Single batch query for alerts across the entire page (no N+1)
        verify(slaAlertRepository, times(1)).findByTicketIdInOrderByTriggeredAtAscIdAsc(List.of(10L, 20L));
    }

    @Test
    void doesNotFabricateTriggeredAtWhenPersistedAlertRowDoesNotExistYet() {
        AssignedTicketRef warningTicket = new AssignedTicketRef(30L, "TKT-30", "Slow login", "IN_PROGRESS", 7L);
        TicketDeadline warningDeadline = deadline(30L, "MEDIUM", "2027-01-02T11:55:00Z", "2027-01-02T12:25:00Z", null);

        when(ticketDeadlineRepository.findAgentAlertDeadlines(
                eq(Set.of(30L)), any(), eq(FIXED_NOW), isNull(), isNull(), eq(false), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(warningDeadline)));
        when(slaAlertRepository.findByTicketIdInOrderByTriggeredAtAscIdAsc(List.of(30L))).thenReturn(List.of());
        when(ticketDeadlineRepository.countAgentWarningAlerts(any(), any(), eq(FIXED_NOW), isNull(), anyBoolean())).thenReturn(1L);
        when(ticketDeadlineRepository.countAgentBreachAlerts(any(), any(), eq(FIXED_NOW), isNull(), anyBoolean())).thenReturn(0L);
        when(ticketDeadlineRepository.countAgentActiveAlerts(any(), any(), eq(FIXED_NOW), isNull())).thenReturn(1L);

        AgentSlaAlertPageResponse page = service().getAlerts(List.of(warningTicket));

        assertThat(page.content().getFirst().alertType()).isEqualTo(AgentSlaAlertType.WARNING);
        assertThat(page.content().getFirst().triggeredAt()).isNull();
        assertThat(page.content().getFirst().alerts()).isEmpty();
    }
}
