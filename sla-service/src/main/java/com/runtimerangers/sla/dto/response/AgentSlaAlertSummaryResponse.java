package com.runtimerangers.sla.dto.response;

/**
 * Scoped summary counts for the authenticated agent's filtered SLA alerts.
 */
public record AgentSlaAlertSummaryResponse(
        long warningCount,
        long breachCount,
        long totalActive
) {
}
