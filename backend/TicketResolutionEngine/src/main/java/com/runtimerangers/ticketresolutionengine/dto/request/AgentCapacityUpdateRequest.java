package com.runtimerangers.ticketresolutionengine.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record AgentCapacityUpdateRequest(
        @NotNull
        @Min(0)
        Integer maxCapacity
) {
}