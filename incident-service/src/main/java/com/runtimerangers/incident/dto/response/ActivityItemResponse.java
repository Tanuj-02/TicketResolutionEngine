package com.runtimerangers.incident.dto.response;

import com.runtimerangers.incident.entity.IncidentActivity;
import com.runtimerangers.incident.enums.ActivityType;
import java.time.Instant;

public record ActivityItemResponse(
        Long id,
        Long incidentId,
        Long actorUserId,
        ActivityType type,
        String message,
        Instant occurredAt
) {
    public static ActivityItemResponse from(IncidentActivity activity) {
        return new ActivityItemResponse(
                activity.getId(),
                activity.getIncident().getId(),
                activity.getActorUserId(),
                activity.getType(),
                activity.getMessage(),
                activity.getOccurredAt()
        );
    }
}
