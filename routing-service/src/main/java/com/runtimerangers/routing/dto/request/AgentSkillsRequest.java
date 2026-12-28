package com.runtimerangers.routing.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.List;

public record AgentSkillsRequest(
        @NotNull(message = "Skill IDs list is required")
        List<
                @NotNull(message = "Skill ID cannot be null")
                @Positive(message = "Skill ID must be positive")
                Long> skillIds
) {
}
