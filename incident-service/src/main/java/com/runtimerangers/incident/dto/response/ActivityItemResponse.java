package com.runtimerangers.incident.dto.response;

import com.runtimerangers.incident.entity.IncidentActivity;
import com.runtimerangers.incident.enums.ActivityType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

@Schema(description = "Single chronological entry in an incident activity timeline.")
public record ActivityItemResponse(
        @Schema(description = "Unique activity record ID", example = "1")
        Long id,
        @Schema(description = "Parent incident ID", example = "10")
        Long incidentId,
        @Schema(description = "Numeric ID of the user who performed the action", example = "101")
        Long actorUserId,
        @Schema(description = "Type of incident activity event", example = "CREATED")
        ActivityType type,
        @Schema(description = "Short description of the activity", example = "Incident created")
        String message,
        @Schema(description = "UTC timestamp when the activity occurred", example = "2026-12-22T10:30:00Z")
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
