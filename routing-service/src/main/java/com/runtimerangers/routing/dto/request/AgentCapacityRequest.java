package com.runtimerangers.routing.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record AgentCapacityRequest(
        @NotNull(message = "Maximum active tickets is required")
        @Min(value = 0, message = "Agent capacity cannot be negative.")
        Integer maxActive
) {
}
