package com.runtimerangers.ticketresolutionengine.dto.request;

import com.runtimerangers.ticketresolutionengine.enums.TicketStatus;
import jakarta.validation.constraints.NotNull;

public record StatusUpdateRequest(

        @NotNull(message = "Ticket status is required")
        TicketStatus status

) {
}
