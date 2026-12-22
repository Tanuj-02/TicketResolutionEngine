package com.runtimerangers.incident.dto.response;

import com.runtimerangers.incident.entity.Incident;
import com.runtimerangers.incident.enums.IncidentSeverity;
import com.runtimerangers.incident.enums.IncidentStatus;

import java.time.Instant;

public record IncidentResponse(
        Long id,
        String code,
        String title,
        String description,
        Long applicationServiceId,
        IncidentSeverity severity,
        IncidentStatus status,
        Long createdByUserId,
        Long assignedResponderId,
        String resolution,
        Instant createdAt,
        Instant acknowledgedAt,
        Instant resolvedAt,
        Instant closedAt,
        Long version
) {
    public static IncidentResponse from(Incident incident) {
        return new IncidentResponse(
                incident.getId(),
                incident.getCode(),
                incident.getTitle(),
                incident.getDescription(),
                incident.getApplicationService() != null ? incident.getApplicationService().getId() : null,
                incident.getSeverity(),
                incident.getStatus(),
                incident.getCreatedByUserId(),
                incident.getAssignedResponderId(),
                incident.getResolution(),
                incident.getCreatedAt(),
                incident.getAcknowledgedAt(),
                incident.getResolvedAt(),
                incident.getClosedAt(),
                incident.getVersion()
        );
    }
}
