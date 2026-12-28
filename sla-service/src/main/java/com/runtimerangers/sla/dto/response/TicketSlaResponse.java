package com.runtimerangers.sla.dto.response;

import java.time.Instant;
import java.util.List;

/**
 * Response contract for GET /api/sla/tickets/{ticketId}.
 * Compatible with frontend TicketSlaPanel and slaHelpers.
 * All timestamps are UTC ISO-8601 instants.
 */
public record TicketSlaResponse(
        Long ticketId,
        String priority,
        Integer targetMinutes,
        Integer warningLeadMinutes,
        Instant createdAt,
        Instant warnAt,
        Instant dueAt,
        Instant resolvedAt,
        String status,
        String outcome,
        List<SlaAlertResponse> alerts
) {
}
