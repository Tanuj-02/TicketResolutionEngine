package com.runtimerangers.ticketresolutionengine.service;

import com.runtimerangers.ticketresolutionengine.dto.request.ResolutionRequest;
import com.runtimerangers.ticketresolutionengine.dto.request.StatusUpdateRequest;
import com.runtimerangers.ticketresolutionengine.dto.response.AgentTicketResponse;
import com.runtimerangers.ticketresolutionengine.entity.Ticket;
import com.runtimerangers.ticketresolutionengine.enums.TicketStatus;
import com.runtimerangers.ticketresolutionengine.exception.BadRequestException;
import com.runtimerangers.ticketresolutionengine.exception.ResourceNotFoundException;
import com.runtimerangers.ticketresolutionengine.repository.TicketRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class AgentService {

    private final TicketRepository ticketRepository;
    private final TicketOutboxService ticketOutboxService;

    public AgentService(
            TicketRepository ticketRepository,
            TicketOutboxService ticketOutboxService
    ) {
        this.ticketRepository = ticketRepository;
        this.ticketOutboxService = ticketOutboxService;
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
            throw new BadRequestException("Current and requested status are required");
        }

        if (requestedStatus == TicketStatus.RESOLVED) {
            return toResponse(resolveTicketInternal(ticket, ticket.getResolution()));
        }

        boolean allowed =
                (currentStatus == TicketStatus.ASSIGNED
                        && requestedStatus == TicketStatus.IN_PROGRESS)
                        || (currentStatus == TicketStatus.RESOLVED
                        && requestedStatus == TicketStatus.CLOSED);

        if (!allowed) {
            throw new BadRequestException("Invalid status transition: "
                    + currentStatus + " -> " + requestedStatus);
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
        Ticket resolvedTicket = resolveTicketInternal(ticket, request.resolution());
        return toResponse(resolvedTicket);
    }

    /**
     * Common business operation for all ticket resolution paths.
     * Prevents duplicate resolution events, records UTC resolvedAt, and persists
     * the ticket.resolved outbox event in the same transaction.
     */
    protected Ticket resolveTicketInternal(Ticket ticket, String resolutionText) {
        if (ticket.getStatus() == TicketStatus.RESOLVED) {
            throw new BadRequestException("Ticket is already RESOLVED");
        }

        if (ticket.getStatus() != TicketStatus.IN_PROGRESS) {
            throw new BadRequestException("Only IN_PROGRESS tickets can be resolved");
        }

        if (resolutionText == null || resolutionText.isBlank()) {
            throw new BadRequestException("Resolution is required before resolving ticket");
        }

        Instant resolvedAt = Instant.now();
        ticket.setResolution(resolutionText.trim());
        ticket.setStatus(TicketStatus.RESOLVED);
        ticket.setResolvedAt(resolvedAt);

        Ticket savedTicket = ticketRepository.save(ticket);
        ticketOutboxService.saveTicketResolvedEvent(savedTicket, resolvedAt);
        return savedTicket;
    }

    private Ticket getAssignedTicket(Long agentId, Long ticketId) {

        return ticketRepository
                .findByIdAndAssignedAgentIdForUpdate(ticketId, agentId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found for this agent"));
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
