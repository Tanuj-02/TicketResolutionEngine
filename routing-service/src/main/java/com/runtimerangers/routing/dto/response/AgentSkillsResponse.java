package com.runtimerangers.routing.dto.response;

import java.util.List;

public record AgentSkillsResponse(
        Long agentId,
        List<SkillResponse> skills
) {
}
