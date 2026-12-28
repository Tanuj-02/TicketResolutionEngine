package com.runtimerangers.routing.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateSkillRequest(
        @NotBlank(message = "Skill name is required")
        @Size(max = 100, message = "Skill name must be at most 100 characters")
        String name,

        @Size(max = 500, message = "Skill description must be at most 500 characters")
        String description,

        Boolean active
) {
}
