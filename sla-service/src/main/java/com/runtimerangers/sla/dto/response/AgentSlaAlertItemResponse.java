package com.runtimerangers.sla.dto.response;

import java.time.Instant;
import java.util.List;

/**
 * Single warning or breach alert entry for a ticket assigned to the authenticated agent.
 * All timestamps are UTC ISO-8601 instants.
 *
 * For resolved/closed historical records (when includeResolved=true), active is false
 * and outcome/resolvedAt preserve the final SLA result without erasing breach history.
 */
public record AgentSlaAlertItemResponse(
        Long ticketId,
        String ticketCode,
        String title,
        String ticketStatus,
        String priority,
        AgentSlaAlertType alertType,
        boolean active,
        String slaStatus,
        String outcome,
        Instant warnAt,
        Instant dueAt,
        Instant resolvedAt,
        Instant triggeredAt,
        List<SlaAlertResponse> alerts
) {
}
