
package com.runtimerangers.routing.dto.response;

import com.runtimerangers.routing.entity.RoutingOutcome;

import java.time.Instant;

public record RoutingAttemptResponse(
        String eventId,
        Long ticketId,
        RoutingOutcome outcome,
        Long selectedAgentId,
        Instant decidedAt
) {
}
