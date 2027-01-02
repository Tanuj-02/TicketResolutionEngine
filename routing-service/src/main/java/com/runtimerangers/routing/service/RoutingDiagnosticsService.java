
package com.runtimerangers.routing.service;

import com.runtimerangers.routing.dto.response.RoutingAttemptResponse;
import com.runtimerangers.routing.repository.RoutingAttemptRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class RoutingDiagnosticsService {

    private final RoutingAttemptRepository routingAttemptRepository;

    public Page<RoutingAttemptResponse> getAttemptsByTicketId(
            Long ticketId,
            Pageable pageable
    ) {
        return routingAttemptRepository.findByTicketId(ticketId, pageable)
                .map(attempt -> new RoutingAttemptResponse(
                        attempt.getEventId(),
                        attempt.getTicketId(),
                        attempt.getOutcome(),
                        attempt.getSelectedAgentId(),
                        attempt.getDecidedAt()
                ));
    }
}

