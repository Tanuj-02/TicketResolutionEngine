package com.runtimerangers.sla.dto.response;

import java.time.Instant;

public record SlaEscalationItemResponse(
        Long ticketId,
        String ticketReference,
        String priority,
        EscalationStatus status,
        Instant slaDeadline,
        Instant resolvedAt,
        long overdueDurationMinutes
) {
}
