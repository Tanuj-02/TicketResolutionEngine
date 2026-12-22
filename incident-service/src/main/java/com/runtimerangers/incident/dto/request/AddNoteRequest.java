package com.runtimerangers.incident.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AddNoteRequest(
        @NotBlank(message = "Note cannot be blank")
        @Size(max = 1000, message = "Note must be at most 1000 characters")
        String note
) {
}
