package com.runtimerangers.ticketresolutionengine.dto.response;

import com.runtimerangers.ticketresolutionengine.enums.AssignmentFailureReason;
import com.runtimerangers.ticketresolutionengine.enums.TicketStatus;

import java.util.UUID;

/**
 * Response returned when an administrator triggers a routing retry for an OPEN, unassigned ticket.
 */
public record RoutingRetryResponse(
        Long ticketId,
        String ticketCode,
        TicketStatus status,
        Long assignedAgentId,
        boolean retryAccepted,
        UUID retryEventId,
        boolean routingRetryPending,
        AssignmentFailureReason assignmentFailureReason
) {
}
