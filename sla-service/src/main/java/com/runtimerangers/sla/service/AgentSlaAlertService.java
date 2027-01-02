package com.runtimerangers.sla.service;

import com.runtimerangers.sla.client.TicketAccessClient.AssignedTicketRef;
import com.runtimerangers.sla.dto.response.AgentSlaAlertItemResponse;
import com.runtimerangers.sla.dto.response.AgentSlaAlertPageResponse;
import com.runtimerangers.sla.dto.response.AgentSlaAlertSummaryResponse;
import com.runtimerangers.sla.dto.response.AgentSlaAlertType;
import com.runtimerangers.sla.dto.response.SlaAlertResponse;
import com.runtimerangers.sla.entity.SlaAlert;
import com.runtimerangers.sla.entity.TicketDeadline;
import com.runtimerangers.sla.exception.BadRequestException;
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
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Read-only service returning paginated, filtered warning and breach SLA alerts
 * strictly scoped to tickets assigned to the authenticated agent.
 *
 * Resolved-ticket rule:
 * - By default (includeResolved=false), active alerts exclude tickets with
 *   deadline.resolvedAt != null or Ticket Service status RESOLVED/CLOSED.
 * - When includeResolved=true, resolved/closed tickets with a genuine historical
 *   BREACH (resolvedAt > dueAt or persisted BREACH alert) or WARNING alert are
 *   included with active=false and their outcome/resolvedAt preserved intact.
 * - Tickets missing a deadline record or with null dueAt are safely excluded.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AgentSlaAlertService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_SEARCH_LENGTH = 100;
    private static final long NO_MATCH_TICKET_ID = -1L;

    private static final Set<String> SUPPORTED_PRIORITIES = Set.of("LOW", "MEDIUM", "HIGH", "CRITICAL");
    private static final Set<String> SUPPORTED_TICKET_STATUSES = Set.of("OPEN", "ASSIGNED", "IN_PROGRESS", "RESOLVED", "CLOSED");
    private static final Set<String> SUPPORTED_SORT_FIELDS = Set.of("dueAt", "ticketId", "priority");

    private final TicketDeadlineRepository ticketDeadlineRepository;
    private final SlaAlertRepository slaAlertRepository;
    private final TicketSlaService ticketSlaService;
    private final Clock clock;

    public AgentSlaAlertPageResponse getAlerts(List<AssignedTicketRef> assignedTickets) {
        return getAlerts(assignedTickets, 0, 10, null, null, null, null, false, "dueAt", "asc");
    }

    public AgentSlaAlertPageResponse getAlerts(
            List<AssignedTicketRef> assignedTickets,
            int page,
            int size,
            String type,
            String priority,
            String ticketStatus,
            String search,
            boolean includeResolved,
            String sortBy,
            String sortDir
    ) {
        if (page < 0) {
            throw new BadRequestException("Page index must be zero or positive.");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BadRequestException("Page size must be between 1 and " + MAX_PAGE_SIZE + ".");
        }

        AgentSlaAlertType normalizedType = parseAlertType(type);
        String normalizedPriority = parsePriority(priority);
        String normalizedTicketStatus = parseTicketStatus(ticketStatus);
        String normalizedSearch = parseSearch(search);
        Sort sort = buildSort(sortBy, sortDir);

        // Resolved/closed ticketStatus requested while excluding resolved alerts -> empty page.
        if (!includeResolved && isSolvedStatusName(normalizedTicketStatus)) {
            return emptyPage(page, size);
        }

        if (assignedTickets == null || assignedTickets.isEmpty()) {
            return emptyPage(page, size);
        }

        Map<Long, AssignedTicketRef> ticketsById = assignedTickets.stream()
                .filter(ticket -> ticket != null && ticket.id() != null && ticket.id() > 0)
                .filter(ticket -> matchesTicketStatus(ticket, normalizedTicketStatus))
                .filter(ticket -> matchesSearch(ticket, normalizedSearch))
                .collect(Collectors.toMap(AssignedTicketRef::id, Function.identity(), (first, second) -> first));

        if (ticketsById.isEmpty()) {
            return emptyPage(page, size);
        }

        Set<Long> solvedIds = ticketsById.values().stream()
                .filter(AgentSlaAlertService::isSolvedTicketStatus)
                .map(AssignedTicketRef::id)
                .collect(Collectors.toSet());
        Set<Long> solvedParam = solvedIds.isEmpty() ? Set.of(NO_MATCH_TICKET_ID) : solvedIds;

        Instant now = clock.instant();
        Pageable pageable = PageRequest.of(page, size, sort);
        String typeParam = normalizedType != null ? normalizedType.name() : null;

        Page<TicketDeadline> deadlinePage = ticketDeadlineRepository.findAgentAlertDeadlines(
                ticketsById.keySet(),
                solvedParam,
                now,
                normalizedPriority,
                typeParam,
                includeResolved,
                pageable
        );

        List<AgentSlaAlertItemResponse> items = mapPageItems(deadlinePage.getContent(), ticketsById, solvedIds, now);
        AgentSlaAlertSummaryResponse summary = computeSummary(ticketsById.keySet(), solvedParam, now, normalizedPriority, includeResolved);

        return new AgentSlaAlertPageResponse(
                items,
                deadlinePage.getNumber(),
                deadlinePage.getSize(),
                deadlinePage.getTotalElements(),
                deadlinePage.getTotalPages(),
                summary
        );
    }

    private AgentSlaAlertType parseAlertType(String rawType) {
        if (rawType == null || rawType.isBlank()) {
            return null;
        }
        String normalized = rawType.trim().toUpperCase(Locale.ROOT);
        try {
            return AgentSlaAlertType.valueOf(normalized);
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException(
                    "Unsupported alert type '" + rawType + "'. Expected one of: WARNING, BREACH."
            );
        }
    }

    private String parsePriority(String rawPriority) {
        if (rawPriority == null || rawPriority.isBlank()) {
            return null;
        }
        String normalized = rawPriority.trim().toUpperCase(Locale.ROOT);
        if (!SUPPORTED_PRIORITIES.contains(normalized)) {
            throw new BadRequestException(
                    "Unsupported priority filter '" + rawPriority + "'. Expected one of: LOW, MEDIUM, HIGH, CRITICAL."
            );
        }
        return normalized;
    }

    private String parseTicketStatus(String rawStatus) {
        if (rawStatus == null || rawStatus.isBlank()) {
            return null;
        }
        String normalized = rawStatus.trim().toUpperCase(Locale.ROOT);
        if (!SUPPORTED_TICKET_STATUSES.contains(normalized)) {
            throw new BadRequestException(
                    "Unsupported ticket status filter '" + rawStatus + "'. Expected one of: OPEN, ASSIGNED, IN_PROGRESS, RESOLVED, CLOSED."
            );
        }
        return normalized;
    }

    private String parseSearch(String rawSearch) {
        if (rawSearch == null || rawSearch.isBlank()) {
            return null;
        }
        String trimmed = rawSearch.trim();
        if (trimmed.length() > MAX_SEARCH_LENGTH) {
            throw new BadRequestException("Search query must be at most " + MAX_SEARCH_LENGTH + " characters.");
        }
        return trimmed.toLowerCase(Locale.ROOT);
    }

    private Sort buildSort(String rawSortBy, String rawSortDir) {
        String sortBy = (rawSortBy == null || rawSortBy.isBlank()) ? "dueAt" : rawSortBy.trim();
        if (!SUPPORTED_SORT_FIELDS.contains(sortBy)) {
            throw new BadRequestException(
                    "Unsupported sortBy field '" + sortBy + "'. Expected one of: dueAt, ticketId, priority."
            );
        }

        String sortDir = (rawSortDir == null || rawSortDir.isBlank()) ? "asc" : rawSortDir.trim().toLowerCase(Locale.ROOT);
        Sort.Direction direction;
        if ("asc".equals(sortDir)) {
            direction = Sort.Direction.ASC;
        } else if ("desc".equals(sortDir)) {
            direction = Sort.Direction.DESC;
        } else {
            throw new BadRequestException(
                    "Unsupported sortDir '" + rawSortDir + "'. Expected one of: asc, desc."
            );
        }

        Sort primary = Sort.by(new Sort.Order(direction, sortBy));
        return "ticketId".equals(sortBy) ? primary : primary.and(Sort.by(Sort.Order.asc("ticketId")));
    }

    private boolean matchesTicketStatus(AssignedTicketRef ticket, String normalizedStatus) {
        if (normalizedStatus == null) {
            return true;
        }
        return ticket.status() != null && normalizedStatus.equalsIgnoreCase(ticket.status().trim());
    }

    private boolean matchesSearch(AssignedTicketRef ticket, String normalizedSearch) {
        if (normalizedSearch == null) {
            return true;
        }
        boolean idMatch = String.valueOf(ticket.id()).contains(normalizedSearch);
        boolean codeMatch = ticket.ticketCode() != null && ticket.ticketCode().toLowerCase(Locale.ROOT).contains(normalizedSearch);
        boolean titleMatch = ticket.title() != null && ticket.title().toLowerCase(Locale.ROOT).contains(normalizedSearch);
        return idMatch || codeMatch || titleMatch;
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

    private static boolean isSolvedStatusName(String normalizedStatus) {
        return "RESOLVED".equals(normalizedStatus) || "CLOSED".equals(normalizedStatus);
    }

    protected static boolean isSolvedTicketStatus(AssignedTicketRef ticket) {
        if (ticket == null || ticket.status() == null) {
            return false;
        }
        return isSolvedStatusName(ticket.status().trim().toUpperCase(Locale.ROOT));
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
