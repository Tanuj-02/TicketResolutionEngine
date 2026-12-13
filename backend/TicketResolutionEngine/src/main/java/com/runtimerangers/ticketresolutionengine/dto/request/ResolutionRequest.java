package com.runtimerangers.ticketresolutionengine.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResolutionRequest(

        @NotBlank(message = "Resolution is required")
        @Size(max = 5000, message = "Resolution cannot exceed 5000 characters")
        String resolution

) {
}
