package com.runtimerangers.sla.dto.response;

import java.time.Instant;

/**
 * Single persisted SLA alert entry exposed in ticket SLA details.
 */
public record SlaAlertResponse(
        String kind,
        Instant triggeredAt
) {
}
