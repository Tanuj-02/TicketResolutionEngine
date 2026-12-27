package com.runtimerangers.routing.dto.response;

import java.util.List;

public record AgentRoutingConfigurationResponse(
        Long agentId,
        List<Long> skillIds,
        List<SkillResponse> skills,
        List<ShiftWindowResponse> shifts,
        Integer maxActive,
        List<CategorySkillResponse> categoryMappings
) {
}
