package com.runtimerangers.routing.dto.response;

import com.runtimerangers.routing.entity.Skill;

public record SkillResponse(
        Long id,
        String name,
        String description,
        boolean active
) {
    public static SkillResponse from(Skill skill) {
        return new SkillResponse(
                skill.getId(),
                skill.getName(),
                skill.getDescription(),
                skill.isActive()
        );
    }
}
