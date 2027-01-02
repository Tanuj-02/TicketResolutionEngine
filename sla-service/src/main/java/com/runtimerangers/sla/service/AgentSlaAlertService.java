package com.runtimerangers.sla.service;

import com.runtimerangers.sla.client.TicketAccessClient.AssignedTicketRef;
import com.runtimerangers.sla.dto.response.AgentSlaAlertItemResponse;
import com.runtimerangers.sla.dto.response.AgentSlaAlertPageResponse;
import com.runtimerangers.sla.dto.response.AgentSlaAlertSummaryResponse;
import com.runtimerangers.sla.dto.response.AgentSlaAlertType;
import com.runtimerangers.sla.dto.response.SlaAlertResponse;
import com.runtimerangers.sla.entity.SlaAlert;
import com.runtimerangers.sla.entity.TicketDeadline;
import com.runtimerangers.sla.repository.SlaAlertRepository;
import com.runtimerangers.sla.repository.TicketDeadlineRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Read-only service returning warning and breach SLA alerts for tickets
 * assigned to the authenticated agent. Reuses TicketSlaService.evaluateState
 * so alert thresholds and lifecycle rules never diverge from the SLA detail
 * or queue endpoints.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AgentSlaAlertService {

    // Sentinel ID that never matches a real positive ticket_id (avoids empty NOT IN clause in SQL/JPQL).
    private static final long NO_MATCH_TICKET_ID = -1L;

    private final TicketDeadlineRepository ticketDeadlineRepository;
    private final SlaAlertRepository slaAlertRepository;
    private final TicketSlaService ticketSlaService;
    private final Clock clock;

    public AgentSlaAlertPageResponse getAlerts(List<AssignedTicketRef> assignedTickets) {
        if (assignedTickets == null || assignedTickets.isEmpty()) {
            return emptyPage(0, 10);
        }

        Map<Long, AssignedTicketRef> ticketsById = assignedTickets.stream()
                .filter(ticket -> ticket != null && ticket.id() != null && ticket.id() > 0)
                .collect(Collectors.toMap(AssignedTicketRef::id, Function.identity(), (first, second) -> first));

        if (ticketsById.isEmpty()) {
            return emptyPage(0, 10);
        }

        Set<Long> solvedIds = ticketsById.values().stream()
                .filter(AgentSlaAlertService::isSolvedTicketStatus)
                .map(AssignedTicketRef::id)
                .collect(Collectors.toSet());
        Set<Long> solvedParam = solvedIds.isEmpty() ? Set.of(NO_MATCH_TICKET_ID) : solvedIds;

        Instant now = clock.instant();
        Pageable pageable = PageRequest.of(0, 10, Sort.by(Sort.Order.asc("dueAt"), Sort.Order.asc("ticketId")));

        Page<TicketDeadline> deadlinePage = ticketDeadlineRepository.findAgentAlertDeadlines(
                ticketsById.keySet(),
                solvedParam,
                now,
                null,
                null,
                false,
                pageable
        );

        List<AgentSlaAlertItemResponse> items = mapPageItems(deadlinePage.getContent(), ticketsById, solvedIds, now);
        AgentSlaAlertSummaryResponse summary = computeSummary(ticketsById.keySet(), solvedParam, now, null, false);

        return new AgentSlaAlertPageResponse(
                items,
                deadlinePage.getNumber(),
                deadlinePage.getSize(),
                deadlinePage.getTotalElements(),
                deadlinePage.getTotalPages(),
                summary
        );
    }

    protected List<AgentSlaAlertItemResponse> mapPageItems(
            List<TicketDeadline> deadlines,
            Map<Long, AssignedTicketRef> ticketsById,
            Set<Long> solvedTicketIds,
            Instant now
    ) {
        if (deadlines.isEmpty()) {
            return List.of();
        }

        List<Long> pageIds = deadlines.stream().map(TicketDeadline::getTicketId).toList();
        Map<Long, List<SlaAlert>> alertsByTicketId = slaAlertRepository
                .findByTicketIdInOrderByTriggeredAtAscIdAsc(pageIds)
                .stream()
                .collect(Collectors.groupingBy(SlaAlert::getTicketId));

        return deadlines.stream()
                .map(deadline -> toItem(
                        ticketsById.get(deadline.getTicketId()),
                        deadline,
                        alertsByTicketId.getOrDefault(deadline.getTicketId(), List.of()),
                        solvedTicketIds.contains(deadline.getTicketId()),
                        now
                ))
                .toList();
    }

    protected AgentSlaAlertSummaryResponse computeSummary(
            Set<Long> ticketIds,
            Set<Long> solvedParam,
            Instant now,
            String priority,
            boolean includeResolved
    ) {
        long warningCount = ticketDeadlineRepository.countAgentWarningAlerts(ticketIds, solvedParam, now, priority, includeResolved);
        long breachCount = ticketDeadlineRepository.countAgentBreachAlerts(ticketIds, solvedParam, now, priority, includeResolved);
        long totalActive = ticketDeadlineRepository.countAgentActiveAlerts(ticketIds, solvedParam, now, priority);
        return new AgentSlaAlertSummaryResponse(warningCount, breachCount, totalActive);
    }

    protected AgentSlaAlertItemResponse toItem(
            AssignedTicketRef ticket,
            TicketDeadline deadline,
            List<SlaAlert> alerts,
            boolean isTicketSolved,
            Instant now
    ) {
        var evaluation = ticketSlaService.evaluateState(deadline, alerts, now);
        boolean isResolved = deadline.getResolvedAt() != null || isTicketSolved;

        SlaAlert breachAlert = alerts.stream()
                .filter(alert -> "BREACH".equalsIgnoreCase(alert.getKind()))
                .findFirst()
                .orElse(null);
        SlaAlert warningAlert = alerts.stream()
                .filter(alert -> "WARNING".equalsIgnoreCase(alert.getKind()))
                .findFirst()
                .orElse(null);

        boolean isBreach = isResolved
                ? (breachAlert != null || (deadline.getResolvedAt() != null && deadline.getDueAt() != null && deadline.getResolvedAt().isAfter(deadline.getDueAt())))
                : "BREACHED".equals(evaluation.status());

        AgentSlaAlertType alertType = isBreach ? AgentSlaAlertType.BREACH : AgentSlaAlertType.WARNING;
        Instant triggeredAt = isBreach
                ? (breachAlert != null ? breachAlert.getTriggeredAt() : null)
                : (warningAlert != null ? warningAlert.getTriggeredAt() : null);

        List<SlaAlertResponse> alertResponses = alerts.stream()
                .map(alert -> new SlaAlertResponse(alert.getKind(), alert.getTriggeredAt()))
                .toList();

        return new AgentSlaAlertItemResponse(
                deadline.getTicketId(),
                ticket != null ? ticket.ticketCode() : null,
                ticket != null ? ticket.title() : null,
                ticket != null ? ticket.status() : null,
                deadline.getPriority(),
                alertType,
                !isResolved,
                evaluation.status(),
                evaluation.outcome(),
                deadline.getWarnAt(),
                deadline.getDueAt(),
                deadline.getResolvedAt(),
                triggeredAt,
                alertResponses
        );
    }

    protected static boolean isSolvedTicketStatus(AssignedTicketRef ticket) {
        if (ticket == null || ticket.status() == null) {
            return false;
        }
        String normalized = ticket.status().trim().toUpperCase();
        return "RESOLVED".equals(normalized) || "CLOSED".equals(normalized);
    }

    protected static AgentSlaAlertPageResponse emptyPage(int page, int size) {
        return new AgentSlaAlertPageResponse(
                List.of(),
                page,
                size,
                0L,
                0,
                new AgentSlaAlertSummaryResponse(0L, 0L, 0L)
        );
    }
}
