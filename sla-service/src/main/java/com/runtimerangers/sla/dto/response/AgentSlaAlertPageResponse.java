package com.runtimerangers.sla.dto.response;

import java.util.List;

/**
 * Paginated response for GET /api/sla/agents/me/alerts.
 * Matches SlaEscalationPageResponse pagination field conventions.
 */
public record AgentSlaAlertPageResponse(
        List<AgentSlaAlertItemResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        AgentSlaAlertSummaryResponse summary
) {
}
