package com.runtimerangers.ticketresolutionengine.service;

import com.runtimerangers.ticketresolutionengine.dto.request.ResolutionRequest;
import com.runtimerangers.ticketresolutionengine.dto.request.StatusUpdateRequest;
import com.runtimerangers.ticketresolutionengine.dto.response.AgentTicketResponse;
import com.runtimerangers.ticketresolutionengine.entity.Ticket;
import com.runtimerangers.ticketresolutionengine.enums.TicketStatus;
import com.runtimerangers.ticketresolutionengine.repository.TicketRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class AgentService {

    private final TicketRepository ticketRepository;

    public AgentService(TicketRepository ticketRepository) {
        this.ticketRepository = ticketRepository;
    }

    // View tickets assigned to an agent
    @Transactional(readOnly = true)
    public List<AgentTicketResponse> getAssignedTickets(Long agentId) {

        return ticketRepository
                .findByAssignedAgent_IdOrderByCreatedAtDesc(agentId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    // Update the status of an assigned ticket
    @Transactional
    public AgentTicketResponse updateStatus(
            Long agentId,
            Long ticketId,
            StatusUpdateRequest request) {

        Ticket ticket = getAssignedTicket(agentId, ticketId);

        TicketStatus currentStatus = ticket.getStatus();
        TicketStatus requestedStatus = request.status();

        if (currentStatus == null || requestedStatus == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Current and requested status are required"
            );
        }

        boolean allowed =
                (currentStatus == TicketStatus.ASSIGNED
                        && requestedStatus == TicketStatus.IN_PROGRESS)
                        || (currentStatus == TicketStatus.IN_PROGRESS
                        && requestedStatus == TicketStatus.RESOLVED
                        && ticket.getResolution() != null
                        && !ticket.getResolution().isBlank())
                        || (currentStatus == TicketStatus.RESOLVED
                        && requestedStatus == TicketStatus.CLOSED);

        if (!allowed) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid status transition: "
                            + currentStatus + " -> " + requestedStatus
            );
        }

        ticket.setStatus(requestedStatus);

        return toResponse(ticketRepository.save(ticket));
    }

    // Save the resolution and resolve the ticket
    @Transactional
    public AgentTicketResponse provideResolution(
            Long agentId,
            Long ticketId,
            ResolutionRequest request) {

        Ticket ticket = getAssignedTicket(agentId, ticketId);

        if (ticket.getStatus() != TicketStatus.IN_PROGRESS) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Only IN_PROGRESS tickets can be resolved"
            );
        }

        ticket.setResolution(request.resolution().trim());
        ticket.setStatus(TicketStatus.RESOLVED);

        return toResponse(ticketRepository.save(ticket));
    }

    private Ticket getAssignedTicket(Long agentId, Long ticketId) {

        return ticketRepository
                .findByIdAndAssignedAgent_Id(ticketId, agentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Ticket not found for this agent"
                ));
    }

    private AgentTicketResponse toResponse(Ticket ticket) {

        return new AgentTicketResponse(
                ticket.getId(),
                ticket.getTicketCode(),
                ticket.getTitle(),
                ticket.getDescription(),
                ticket.getStatus(),
                ticket.getResolution(),
                ticket.getAssignedAgent() != null
                        ? ticket.getAssignedAgent().getId()
                        : null,
                ticket.getCreatedAt(),
                ticket.getUpdatedAt()
        );
    }
}

