package com.runtimerangers.routing.dto.response;

import java.util.List;

public record AgentShiftsResponse(
        Long agentId,
        List<ShiftWindowResponse> shifts
) {
}
