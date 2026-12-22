package com.runtimerangers.incident.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResolveIncidentRequest(
        @NotBlank(message = "Resolution cannot be blank")
        @Size(max = 5000, message = "Resolution must be at most 5000 characters")
        String resolution
) {
}
