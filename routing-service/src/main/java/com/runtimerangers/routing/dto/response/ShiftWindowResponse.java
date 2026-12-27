package com.runtimerangers.routing.dto.response;

import com.runtimerangers.routing.entity.AgentShift;

import java.time.Instant;

public record ShiftWindowResponse(
        Long id,
        Instant startsAt,
        Instant endsAt
) {
    public static ShiftWindowResponse from(AgentShift shift) {
        return new ShiftWindowResponse(shift.getId(), shift.getStartsAt(), shift.getEndsAt());
    }
}
