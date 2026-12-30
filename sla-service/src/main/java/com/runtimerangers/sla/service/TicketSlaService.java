package com.runtimerangers.sla.service;

import com.runtimerangers.sla.client.TicketAccessClient.AssignedTicketRef;
import com.runtimerangers.sla.dto.response.AgentSlaQueueItemResponse;
import com.runtimerangers.sla.dto.response.SlaAlertResponse;
import com.runtimerangers.sla.dto.response.TicketSlaResponse;
import com.runtimerangers.sla.entity.SlaAlert;
import com.runtimerangers.sla.entity.TicketDeadline;
import com.runtimerangers.sla.repository.SlaAlertRepository;
import com.runtimerangers.sla.repository.TicketDeadlineRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Read-only service returning SLA deadlines, persisted alerts, and derived
 * lifecycle status for a single ticket.
 *
 * State and boundary semantics match SlaLifecycleService and DeadlineScanner:
 * - resolvedAt <= dueAt => RESOLVED_ON_TIME (outcome ON_TIME)
 * - resolvedAt > dueAt  => RESOLVED_LATE (outcome LATE)
 * - dueAt == null       => PENDING_CREATION
 * - now > dueAt or BREACH alert  => BREACHED
 * - now >= warnAt or WARNING alert => DUE_SOON
 * - otherwise           => ON_TRACK
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TicketSlaService {

    private final TicketDeadlineRepository ticketDeadlineRepository;
    private final SlaAlertRepository slaAlertRepository;
    private final Clock clock;

    public TicketSlaResponse getTicketSla(Long ticketId) {
        TicketDeadline deadline = ticketDeadlineRepository.findById(ticketId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "SLA record not found for this ticket."
                ));

        List<SlaAlert> alerts = slaAlertRepository.findByTicketIdOrderByTriggeredAtAscIdAsc(ticketId);
        Instant now = clock.instant();

        SlaEvaluation evaluation = evaluateState(deadline, alerts, now);
        List<SlaAlertResponse> alertResponses = alerts.stream()
                .map(alert -> new SlaAlertResponse(alert.getKind(), alert.getTriggeredAt()))
                .toList();

        return new TicketSlaResponse(
                deadline.getTicketId(),
                deadline.getPriority(),
                deadline.getTargetMinutes(),
                deadline.getWarningLeadMinutes(),
                deadline.getCreatedAt(),
                deadline.getWarnAt(),
                deadline.getDueAt(),
                deadline.getResolvedAt(),
                evaluation.status(),
                evaluation.outcome(),
                alertResponses
        );
    }

    /**
     * Batch-loads SLA deadlines and alerts for the given assigned tickets
     * without N+1 queries, reusing evaluateState for consistent lifecycle rules.
     */
    public List<AgentSlaQueueItemResponse> getAgentSlaQueue(List<AssignedTicketRef> assignedTickets) {
        if (assignedTickets == null || assignedTickets.isEmpty()) {
            return List.of();
        }

        List<Long> ticketIds = assignedTickets.stream()
                .map(AssignedTicketRef::id)
                .filter(id -> id != null && id > 0)
                .distinct()
                .toList();

        if (ticketIds.isEmpty()) {
            return List.of();
        }

        Map<Long, TicketDeadline> deadlinesByTicketId = ticketDeadlineRepository
                .findByTicketIdIn(ticketIds)
                .stream()
                .collect(Collectors.toMap(TicketDeadline::getTicketId, Function.identity()));

        Map<Long, List<SlaAlert>> alertsByTicketId = slaAlertRepository
                .findByTicketIdInOrderByTriggeredAtAscIdAsc(ticketIds)
                .stream()
                .collect(Collectors.groupingBy(SlaAlert::getTicketId));

        Instant now = clock.instant();

        return assignedTickets.stream()
                .filter(ticket -> ticket != null && ticket.id() != null && ticket.id() > 0)
                .map(ticket -> toQueueItem(
                        ticket,
                        deadlinesByTicketId.get(ticket.id()),
                        alertsByTicketId.getOrDefault(ticket.id(), List.of()),
                        now
                ))
                .toList();
    }

    private AgentSlaQueueItemResponse toQueueItem(
            AssignedTicketRef ticket,
            TicketDeadline deadline,
            List<SlaAlert> alerts,
            Instant now
    ) {
        if (deadline == null) {
            return new AgentSlaQueueItemResponse(
                    ticket.id(),
                    ticket.ticketCode(),
                    ticket.title(),
                    ticket.status(),
                    null,
                    null,
                    null,
                    null,
                    "SLA_UNAVAILABLE",
                    null,
                    List.of()
            );
        }

        SlaEvaluation evaluation = evaluateState(deadline, alerts, now);
        List<SlaAlertResponse> alertResponses = alerts.stream()
                .map(alert -> new SlaAlertResponse(alert.getKind(), alert.getTriggeredAt()))
                .toList();

        return new AgentSlaQueueItemResponse(
                ticket.id(),
                ticket.ticketCode(),
                ticket.title(),
                ticket.status(),
                deadline.getPriority(),
                deadline.getWarnAt(),
                deadline.getDueAt(),
                deadline.getResolvedAt(),
                evaluation.status(),
                evaluation.outcome(),
                alertResponses
        );
    }

    private SlaEvaluation evaluateState(TicketDeadline deadline, List<SlaAlert> alerts, Instant now) {
        Instant dueAt = deadline.getDueAt();
        Instant warnAt = deadline.getWarnAt();
        Instant resolvedAt = deadline.getResolvedAt();

        if (dueAt == null) {
            return new SlaEvaluation("PENDING_CREATION", null);
        }

        if (resolvedAt != null) {
            if (!resolvedAt.isAfter(dueAt)) {
                return new SlaEvaluation("RESOLVED_ON_TIME", "ON_TIME");
            }
            return new SlaEvaluation("RESOLVED_LATE", "LATE");
        }

        boolean hasBreachAlert = alerts.stream().anyMatch(alert -> "BREACH".equalsIgnoreCase(alert.getKind()));
        boolean hasWarningAlert = alerts.stream().anyMatch(alert -> "WARNING".equalsIgnoreCase(alert.getKind()));

        if (hasBreachAlert || now.isAfter(dueAt)) {
            return new SlaEvaluation("BREACHED", null);
        }

        if (hasWarningAlert || (warnAt != null && !now.isBefore(warnAt))) {
            return new SlaEvaluation("DUE_SOON", null);
        }

        return new SlaEvaluation("ON_TRACK", null);
    }

    private record SlaEvaluation(String status, String outcome) {
    }
}
