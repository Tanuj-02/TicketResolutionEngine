package com.runtimerangers.incident.dto;

import com.runtimerangers.incident.enums.IncidentSeverity;
import jakarta.validation.constraints.*;

public record CreateIncidentRequest(
        @NotBlank @Size(max = 150) String title,
        @NotBlank @Size(max = 10000) String description,
        @NotNull @Positive Long applicationServiceId,
        @NotNull IncidentSeverity severity) {}
