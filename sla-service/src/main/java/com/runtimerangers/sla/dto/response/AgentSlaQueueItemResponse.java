package com.runtimerangers.sla.dto.response;

import java.time.Instant;
import java.util.List;

/**
 * Bulk SLA summary item for an agent's assigned-ticket queue
 * (GET /api/sla/agents/me/tickets).
 *
 * Reuses SlaAlertResponse and the same UTC Instant timestamps, status, and
 * outcome semantics as TicketSlaResponse. When a ticket has no persisted SLA
 * record yet, status is "SLA_UNAVAILABLE" and SLA timestamps are null.
 */
public record AgentSlaQueueItemResponse(
        Long ticketId,
        String ticketCode,
        String title,
        String ticketStatus,
        String priority,
        Instant warnAt,
        Instant dueAt,
        Instant resolvedAt,
        String status,
        String outcome,
        List<SlaAlertResponse> alerts
) {
}
