package com.runtimerangers.sla.dto.response;

public record SlaEscalationSummaryResponse(
        long activeBreaches,
        long resolvedLateTickets
) {
}
