package com.runtimerangers.routing.dto.response;

public record CategorySkillResponse(
        Long categoryId,
        Long skillId,
        String skillName,
        boolean skillActive
) {
}
