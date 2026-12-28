package com.runtimerangers.routing.dto.response;

public record AgentCapacityResponse(
        Long agentId,
        Integer maxActive
) {
}
