package com.runtimerangers.routing.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.List;

public record AgentRoutingConfigurationRequest(
        List<
                @NotNull(message = "Skill ID cannot be null")
                @Positive(message = "Skill ID must be positive")
                Long> skillIds,

        @Valid
        List<@NotNull(message = "Shift entry cannot be null") ShiftWindowRequest> shifts,

        @Min(value = 0, message = "Agent capacity cannot be negative.")
        Integer maxActive
) {
}
