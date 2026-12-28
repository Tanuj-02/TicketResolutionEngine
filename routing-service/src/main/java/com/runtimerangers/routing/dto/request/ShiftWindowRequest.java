package com.runtimerangers.routing.dto.request;

import jakarta.validation.constraints.NotNull;

import java.time.Instant;

public record ShiftWindowRequest(
        @NotNull(message = "Shift start time is required")
        Instant startsAt,

        @NotNull(message = "Shift end time is required")
        Instant endsAt
) {
}
