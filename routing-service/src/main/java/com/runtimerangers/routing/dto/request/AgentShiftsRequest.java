package com.runtimerangers.routing.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record AgentShiftsRequest(
        @NotNull(message = "Shifts list is required")
        @Valid
        List<@NotNull(message = "Shift entry cannot be null") ShiftWindowRequest> shifts
) {
}
