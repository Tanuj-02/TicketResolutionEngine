package com.runtimerangers.ticketresolutionengine.service;

import com.runtimerangers.ticketresolutionengine.dto.request.AssignmentRequest;
import com.runtimerangers.ticketresolutionengine.dto.response.AgentTicketResponse;
import com.runtimerangers.ticketresolutionengine.entity.Ticket;
import com.runtimerangers.ticketresolutionengine.entity.User;
import com.runtimerangers.ticketresolutionengine.enums.Role;
import com.runtimerangers.ticketresolutionengine.enums.TicketStatus;
import com.runtimerangers.ticketresolutionengine.repository.TicketRepository;
import com.runtimerangers.ticketresolutionengine.repository.UserRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AdminService {

    private final TicketRepository ticketRepository;
    private final UserRepository userRepository;

    public AdminService(
            TicketRepository ticketRepository,
            UserRepository userRepository) {

        this.ticketRepository = ticketRepository;
        this.userRepository = userRepository;
    }

    // Assign ticket to agent
    @Transactional
    public AgentTicketResponse assignTicket(AssignmentRequest request) {

        // Find ticket
        Ticket ticket = ticketRepository.findById(request.getTicketId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Ticket not found"
                ));

        // Find agent and validate role
        User agent = userRepository
                .findByIdAndRole(request.getAssigneeId(), Role.AGENT)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Agent not found"
                ));

        // Check whether agent is active
        if (!agent.isEnabled()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Agent is disabled"
            );
        }

        // Assign agent to ticket
        ticket.setAssignedAgent(agent);

        // Update ticket status
        ticket.setStatus(TicketStatus.ASSIGNED);

        // Save updated ticket
        Ticket savedTicket = ticketRepository.save(ticket);

        // Return response
        return new AgentTicketResponse(
                savedTicket.getId(),
                savedTicket.getTicketCode(),
                savedTicket.getTitle(),
                savedTicket.getDescription(),
                savedTicket.getStatus(),
                savedTicket.getResolution(),
                agent.getId(),
                savedTicket.getCreatedAt(),
                savedTicket.getUpdatedAt()
        );
    }
}