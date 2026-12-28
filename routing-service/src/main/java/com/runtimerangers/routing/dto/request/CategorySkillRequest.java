package com.runtimerangers.routing.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record CategorySkillRequest(
        @NotNull(message = "Skill ID is required")
        @Positive(message = "Skill ID must be positive")
        Long skillId
) {
}
