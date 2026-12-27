package com.runtimerangers.ticketresolutionengine.mapper;

import com.runtimerangers.ticketresolutionengine.dto.response.TicketResponse;
import com.runtimerangers.ticketresolutionengine.entity.Ticket;
import com.runtimerangers.ticketresolutionengine.entity.User;
import com.runtimerangers.ticketresolutionengine.enums.AssignmentFailureReason;
import org.springframework.stereotype.Component;

@Component
public class TicketMapper {

    public TicketResponse toResponse(Ticket ticket) {
        return toResponse(ticket, ticket.getAssignmentFailureReason());
    }

    /**
     * The overload is retained for compatibility with existing callers.
     * The persisted entity reason takes precedence when the argument is null.
     */
    public TicketResponse toResponse(
            Ticket ticket,
            AssignmentFailureReason failureReason
    ) {
        User creator = ticket.getCreatedBy();
        User agent = ticket.getAssignedAgent();

        AssignmentFailureReason effectiveReason = failureReason != null
                ? failureReason
                : ticket.getAssignmentFailureReason();

        return new TicketResponse(
                ticket.getId(),
                ticket.getTicketCode(),
                ticket.getTitle(),
                ticket.getDescription(),
                ticket.getCategory().getId(),
                ticket.getCategory().getName(),
                ticket.getPriority(),
                ticket.getStatus(),
                creator.getId(),
                creator.getUsername(),
                agent != null ? agent.getId() : null,
                agent != null ? agent.getUsername() : null,
                ticket.getCreatedAt(),
                ticket.getUpdatedAt(),
                ticket.getResolution(),
                effectiveReason
        );
    }
}
