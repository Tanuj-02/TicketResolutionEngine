package com.runtimerangers.incident.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ApplicationServiceRequest(

        @NotBlank(message = "Service name is required")
        @Size(max = 120)
        String name,

        @NotBlank(message = "Environment is required")
        @Size(max = 40)
        String environment,

        @Size(max = 500)
        String description

) {}
