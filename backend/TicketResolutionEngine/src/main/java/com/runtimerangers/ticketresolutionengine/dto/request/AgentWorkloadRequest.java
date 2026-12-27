package com.runtimerangers.ticketresolutionengine.dto.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.List;

public record AgentWorkloadRequest(
        @NotEmpty
        List<@NotNull @Positive Long> agentIds
) {
}