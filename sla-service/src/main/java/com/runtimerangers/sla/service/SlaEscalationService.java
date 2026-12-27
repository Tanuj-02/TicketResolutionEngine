package com.runtimerangers.sla.service;

import com.runtimerangers.sla.dto.response.EscalationStatus;
import com.runtimerangers.sla.dto.response.SlaEscalationItemResponse;
import com.runtimerangers.sla.dto.response.SlaEscalationPageResponse;
import com.runtimerangers.sla.dto.response.SlaEscalationSummaryResponse;
import com.runtimerangers.sla.entity.TicketDeadline;
import com.runtimerangers.sla.exception.BadRequestException;
import com.runtimerangers.sla.repository.TicketDeadlineRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SlaEscalationService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final Set<String> SUPPORTED_PRIORITIES = Set.of("LOW", "MEDIUM", "HIGH", "CRITICAL");

    private final TicketDeadlineRepository ticketDeadlineRepository;
    private final Clock clock;

    public SlaEscalationPageResponse getEscalations(int page, int size, String priority, String status) {
        if (page < 0) {
            throw new BadRequestException("Page index must be zero or positive.");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BadRequestException("Page size must be between 1 and " + MAX_PAGE_SIZE + ".");
        }

        String normalizedPriority = parsePriorityFilter(priority);
        EscalationStatus statusFilter = parseStatusFilter(status);

        Instant now = clock.instant();
        Pageable pageable = PageRequest.of(page, size);

        Page<TicketDeadline> resultPage = switch (statusFilter) {
            case ACTIVE -> ticketDeadlineRepository.findActiveEscalations(now, normalizedPriority, pageable);
            case RESOLVED_LATE -> ticketDeadlineRepository.findResolvedLateEscalations(normalizedPriority, pageable);
            case null -> ticketDeadlineRepository.findAllEscalations(now, normalizedPriority, pageable);
        };

        List<SlaEscalationItemResponse> items = resultPage.getContent().stream()
                .map(deadline -> toItem(deadline, now))
                .toList();

        SlaEscalationSummaryResponse summary = new SlaEscalationSummaryResponse(
                ticketDeadlineRepository.countActiveBreaches(now, normalizedPriority),
                ticketDeadlineRepository.countResolvedLate(normalizedPriority)
        );

        return new SlaEscalationPageResponse(
                items,
                resultPage.getNumber(),
                resultPage.getSize(),
                resultPage.getTotalElements(),
                resultPage.getTotalPages(),
                summary
        );
    }

    private String parsePriorityFilter(String rawPriority) {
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

    private EscalationStatus parseStatusFilter(String rawStatus) {
        if (rawStatus == null || rawStatus.isBlank()) {
            return null;
        }
        String normalized = rawStatus.trim().toUpperCase(Locale.ROOT);
        try {
            return EscalationStatus.valueOf(normalized);
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException(
                    "Unsupported status filter '" + rawStatus + "'. Expected one of: ACTIVE, RESOLVED_LATE."
            );
        }
    }

    protected SlaEscalationItemResponse toItem(TicketDeadline deadline, Instant now) {
        boolean resolved = deadline.getResolvedAt() != null;
        EscalationStatus status = resolved ? EscalationStatus.RESOLVED_LATE : EscalationStatus.ACTIVE;
        Instant comparisonEnd = resolved ? deadline.getResolvedAt() : now;
        long overdueMinutes = Math.max(0L, Duration.between(deadline.getDueAt(), comparisonEnd).toMinutes());

        return new SlaEscalationItemResponse(
                deadline.getTicketId(),
                "TKT-" + deadline.getTicketId(),
                deadline.getPriority(),
                status,
                deadline.getDueAt(),
                deadline.getResolvedAt(),
                overdueMinutes
        );
    }
}
