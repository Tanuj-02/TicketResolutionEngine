package com.runtimerangers.incident.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record IncidentAssignmentRequest(

        @NotNull(message = "Responder ID is required")
        @Positive(message = "Responder ID must be positive")
        Long assignedResponderId

) {}