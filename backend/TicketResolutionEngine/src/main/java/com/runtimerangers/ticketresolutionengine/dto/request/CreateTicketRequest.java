package com.runtimerangers.ticketresolutionengine.dto.request;




import com.runtimerangers.ticketresolutionengine.enums.TicketPriority;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreateTicketRequest(

        @NotBlank(message = "Ticket title is required")
        @Size(
                max = 150,
                message = "Title cannot exceed 150 characters"
        )
        String title,

        @NotBlank(message = "Ticket description is required")
        @Size(
                max = 5000,
                message = "Description cannot exceed 5000 characters"
        )
        String description,

        @NotNull(message = "Category is required")
        @Positive(message = "Category ID must be positive")
        Long categoryId,

        @NotNull(message = "Priority is required")
        TicketPriority priority

) {
}

