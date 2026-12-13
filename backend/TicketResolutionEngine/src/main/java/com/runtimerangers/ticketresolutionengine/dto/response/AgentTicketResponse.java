package com.runtimerangers.ticketresolutionengine.dto.response;

import com.runtimerangers.ticketresolutionengine.enums.TicketStatus;

import java.time.LocalDateTime;

public record AgentTicketResponse(
        Long id,
        String ticketCode,
        String title,
        String description,
        TicketStatus status,
        String resolution,
        Long assignedAgentId,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}

