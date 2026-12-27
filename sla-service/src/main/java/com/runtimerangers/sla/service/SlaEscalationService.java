package com.runtimerangers.sla.service;

import com.runtimerangers.sla.dto.response.EscalationStatus;
import com.runtimerangers.sla.dto.response.SlaEscalationItemResponse;
import com.runtimerangers.sla.dto.response.SlaEscalationPageResponse;
import com.runtimerangers.sla.dto.response.SlaEscalationSummaryResponse;
import com.runtimerangers.sla.entity.TicketDeadline;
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

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SlaEscalationService {

    private static final int MAX_PAGE_SIZE = 100;

    private final TicketDeadlineRepository ticketDeadlineRepository;
    private final Clock clock;

    public SlaEscalationPageResponse getEscalations(int page, int size) {
        if (page < 0) {
            throw new IllegalArgumentException("Page index must be zero or positive.");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException("Page size must be between 1 and " + MAX_PAGE_SIZE + ".");
        }

        Instant now = clock.instant();
        Pageable pageable = PageRequest.of(page, size);
        Page<TicketDeadline> resultPage = ticketDeadlineRepository.findEscalations(now, pageable);

        List<SlaEscalationItemResponse> items = resultPage.getContent().stream()
                .map(deadline -> toItem(deadline, now))
                .toList();

        SlaEscalationSummaryResponse summary = new SlaEscalationSummaryResponse(
                ticketDeadlineRepository.countActiveBreaches(now),
                ticketDeadlineRepository.countResolvedLate()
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
