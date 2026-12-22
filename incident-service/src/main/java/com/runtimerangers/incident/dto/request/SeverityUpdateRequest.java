package com.runtimerangers.incident.dto.request;

import com.runtimerangers.incident.enums.IncidentSeverity;
import jakarta.validation.constraints.NotNull;

public record SeverityUpdateRequest(

        @NotNull(message = "Severity is required")
        IncidentSeverity severity

) {}