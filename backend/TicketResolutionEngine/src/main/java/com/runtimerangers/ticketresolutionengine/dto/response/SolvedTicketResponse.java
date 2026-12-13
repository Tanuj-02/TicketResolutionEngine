package com.runtimerangers.ticketresolutionengine.dto.response;

import com.runtimerangers.ticketresolutionengine.enums.TicketStatus;

public record SolvedTicketResponse(Long id, String ticketCode, String title,
                                   String description, String categoryName,
                                   String resolution, TicketStatus status) {
}
