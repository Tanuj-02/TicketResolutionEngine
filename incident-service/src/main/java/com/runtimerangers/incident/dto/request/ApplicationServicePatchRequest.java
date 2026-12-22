package com.runtimerangers.incident.dto.request;

import jakarta.validation.constraints.Size;

public record ApplicationServicePatchRequest(

        @Size(max = 120)
        String name,

        @Size(max = 40)
        String environment,

        @Size(max = 500)
        String description,

        Boolean active

) {}
