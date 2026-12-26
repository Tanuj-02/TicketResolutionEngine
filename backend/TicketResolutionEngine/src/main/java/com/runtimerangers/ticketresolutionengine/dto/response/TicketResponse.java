
package com.runtimerangers.ticketresolutionengine.dto.response;

import com.runtimerangers.ticketresolutionengine.enums.AssignmentFailureReason;
import com.runtimerangers.ticketresolutionengine.enums.Priority;
import com.runtimerangers.ticketresolutionengine.enums.TicketStatus;

import java.time.LocalDateTime;

public record TicketResponse(

        Long id,

        String ticketCode,

        String title,

        String description,

        Long categoryId,

        String categoryName,

        Priority priority,

        TicketStatus status,

        Long createdById,

        String createdByName,

        Long assignedAgentId,

        String assignedAgentName,

        LocalDateTime createdAt,

        LocalDateTime updatedAt,

        String resolution,

        AssignmentFailureReason assignmentFailureReason

) {
}
