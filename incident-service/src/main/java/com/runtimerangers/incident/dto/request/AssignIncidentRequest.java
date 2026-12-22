
package com.runtimerangers.incident.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AssignIncidentRequest {

    @NotNull(message = "Agent ID is required")
    @Positive(message = "Agent ID must be positive")
    private Long agentId;
}
