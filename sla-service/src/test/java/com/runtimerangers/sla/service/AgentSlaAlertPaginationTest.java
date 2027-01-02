package com.runtimerangers.sla.service;

import com.runtimerangers.sla.client.TicketAccessClient.AssignedTicketRef;
import com.runtimerangers.sla.dto.response.AgentSlaAlertPageResponse;
import com.runtimerangers.sla.dto.response.AgentSlaAlertType;
import com.runtimerangers.sla.entity.SlaAlert;
import com.runtimerangers.sla.entity.TicketDeadline;
import com.runtimerangers.sla.exception.BadRequestException;
import com.runtimerangers.sla.repository.SlaAlertRepository;
import com.runtimerangers.sla.repository.TicketDeadlineRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AgentSlaAlertPaginationTest {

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

    @Test
    void rejectsInvalidPaginationAndFilterAndSortParameters() {
        List<AssignedTicketRef> tickets = List.of(new AssignedTicketRef(1L, "TKT-1", "Issue", "IN_PROGRESS", 7L));

        assertThatThrownBy(() -> service().getAlerts(tickets, -1, 10, null, null, null, null, false, "dueAt", "asc"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service().getAlerts(tickets, 0, 0, null, null, null, null, false, "dueAt", "asc"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service().getAlerts(tickets, 0, 101, null, null, null, null, false, "dueAt", "asc"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service().getAlerts(tickets, 0, 10, "CRITICAL", null, null, null, false, "dueAt", "asc"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service().getAlerts(tickets, 0, 10, null, "URGENT", null, null, false, "dueAt", "asc"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service().getAlerts(tickets, 0, 10, null, null, "INVALID", null, false, "dueAt", "asc"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service().getAlerts(tickets, 0, 10, null, null, null, null, false, "createdAt", "asc"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service().getAlerts(tickets, 0, 10, null, null, null, null, false, "dueAt", "sideways"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service().getAlerts(tickets, 0, 10, null, null, null, "x".repeat(101), false, "dueAt", "asc"))
                .isInstanceOf(BadRequestException.class);

        verifyNoInteractions(ticketDeadlineRepository, slaAlertRepository);
    }

    @Test
    void returnsEmptyPageWhenResolvedStatusFilteredWithIncludeResolvedFalse() {
        List<AssignedTicketRef> tickets = List.of(new AssignedTicketRef(1L, "TKT-1", "Solved", "RESOLVED", 7L));

        AgentSlaAlertPageResponse page = service().getAlerts(tickets, 0, 10, null, null, "RESOLVED", null, false, "dueAt", "asc");

        assertThat(page.content()).isEmpty();
        assertThat(page.totalElements()).isZero();
        verifyNoInteractions(ticketDeadlineRepository, slaAlertRepository);
    }

    @Test
    void appliesSearchStatusFilterAndDeterministicSortTieBreaker() {
        List<AssignedTicketRef> tickets = List.of(
                new AssignedTicketRef(10L, "TKT-10", "VPN disconnect", "IN_PROGRESS", 7L),
                new AssignedTicketRef(20L, "TKT-20", "Printer jam", "ASSIGNED", 7L)
        );

        when(ticketDeadlineRepository.findAgentAlertDeadlines(
                eq(Set.of(10L)), any(), eq(FIXED_NOW), eq("HIGH"), eq("BREACH"), eq(false), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));
        when(ticketDeadlineRepository.countAgentWarningAlerts(eq(Set.of(10L)), any(), eq(FIXED_NOW), eq("HIGH"), eq(false)))
                .thenReturn(0L);
        when(ticketDeadlineRepository.countAgentBreachAlerts(eq(Set.of(10L)), any(), eq(FIXED_NOW), eq("HIGH"), eq(false)))
                .thenReturn(0L);
        when(ticketDeadlineRepository.countAgentActiveAlerts(eq(Set.of(10L)), any(), eq(FIXED_NOW), eq("HIGH")))
                .thenReturn(0L);

        service().getAlerts(tickets, 2, 20, "breach", "high", "in_progress", "vpn", false, "priority", "desc");

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(ticketDeadlineRepository).findAgentAlertDeadlines(
                eq(Set.of(10L)), any(), eq(FIXED_NOW), eq("HIGH"), eq("BREACH"), eq(false), pageableCaptor.capture());

        Pageable pageable = pageableCaptor.getValue();
        assertThat(pageable.getPageNumber()).isEqualTo(2);
        assertThat(pageable.getPageSize()).isEqualTo(20);
        assertThat(pageable.getSort()).containsExactly(
                new Sort.Order(Sort.Direction.DESC, "priority"),
                new Sort.Order(Sort.Direction.ASC, "ticketId")
        );
    }

    @Test
    void mapsHistoricalResolvedLateItemAsInactiveBreachPreservingOutcome() {
        TicketDeadline late = new TicketDeadline();
        late.setTicketId(55L);
        late.setPriority("HIGH");
        late.setWarnAt(Instant.parse("2027-01-02T09:30:00Z"));
        late.setDueAt(Instant.parse("2027-01-02T10:00:00Z"));
        late.setResolvedAt(Instant.parse("2027-01-02T10:15:00Z"));

        SlaAlert breach = new SlaAlert();
        ReflectionTestUtils.setField(breach, "ticketId", 55L);
        ReflectionTestUtils.setField(breach, "kind", "BREACH");
        ReflectionTestUtils.setField(breach, "triggeredAt", Instant.parse("2027-01-02T10:00:00Z"));

        AssignedTicketRef ticket = new AssignedTicketRef(55L, "TKT-55", "Late fix", "RESOLVED", 7L);

        when(ticketDeadlineRepository.findAgentAlertDeadlines(
                eq(Set.of(55L)), eq(Set.of(55L)), eq(FIXED_NOW), any(), any(), eq(true), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(late)));
        when(slaAlertRepository.findByTicketIdInOrderByTriggeredAtAscIdAsc(List.of(55L)))
                .thenReturn(List.of(breach));
        when(ticketDeadlineRepository.countAgentWarningAlerts(any(), any(), eq(FIXED_NOW), any(), eq(true))).thenReturn(0L);
        when(ticketDeadlineRepository.countAgentBreachAlerts(any(), any(), eq(FIXED_NOW), any(), eq(true))).thenReturn(1L);
        when(ticketDeadlineRepository.countAgentActiveAlerts(any(), any(), eq(FIXED_NOW), any())).thenReturn(0L);

        AgentSlaAlertPageResponse page = service().getAlerts(List.of(ticket), 0, 10, null, null, null, null, true, "dueAt", "asc");

        assertThat(page.content()).hasSize(1);
        assertThat(page.content().getFirst().alertType()).isEqualTo(AgentSlaAlertType.BREACH);
        assertThat(page.content().getFirst().active()).isFalse();
        assertThat(page.content().getFirst().slaStatus()).isEqualTo("RESOLVED_LATE");
        assertThat(page.content().getFirst().outcome()).isEqualTo("LATE");
        assertThat(page.summary().breachCount()).isEqualTo(1L);
        assertThat(page.summary().totalActive()).isZero();
    }
}
