package com.runtimerangers.ticketresolutionengine.service;
import org.springframework.data.domain.Pageable;
import com.runtimerangers.ticketresolutionengine.dto.response.UserSummaryResponse;
import org.springframework.data.domain.Page;
import com.runtimerangers.ticketresolutionengine.dto.request.UpdateUserRoleRequest;
import com.runtimerangers.ticketresolutionengine.dto.response.UserRoleResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import com.runtimerangers.ticketresolutionengine.exception.*;
import com.runtimerangers.ticketresolutionengine.dto.request.AssignmentRequest;
import com.runtimerangers.ticketresolutionengine.dto.response.AgentTicketResponse;
import com.runtimerangers.ticketresolutionengine.entity.Ticket;
import com.runtimerangers.ticketresolutionengine.entity.User;
import com.runtimerangers.ticketresolutionengine.enums.Role;
import com.runtimerangers.ticketresolutionengine.enums.TicketStatus;
import com.runtimerangers.ticketresolutionengine.repository.TicketRepository;
import com.runtimerangers.ticketresolutionengine.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


@Service
public class AdminService {

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public Page<UserSummaryResponse> getUsers(
            String search, Role role, Boolean enabled, Pageable pageable) {
        return userRepository.searchUsers(search.trim(), role, enabled, pageable)
                .map(user -> new UserSummaryResponse(
                        user.getId(), user.getUsername(), user.getEmail(), user.getRole(), user.isEnabled()));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public void verifyAgent(Long agentId) {

        User agent = userRepository
                .findByIdAndRole(agentId, Role.AGENT)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Agent not found")
                );

        if (!agent.isEnabled()) {
            throw new BadRequestException("Agent is disabled");
        }
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public UserRoleResponse updateUserRole(
            Long userId, UpdateUserRoleRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        user.setRole(request.role());
        userRepository.save(user);
        return new UserRoleResponse(
                user.getId(), user.getUsername(), user.getEmail(), user.getRole());
    }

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
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found"
                ));

        // Find agent and validate role
        User agent = userRepository
                .findByIdAndRole(request.getAssigneeId(), Role.AGENT)
                .orElseThrow(() -> new ResourceNotFoundException("Agent not found"
                ));

        // Check whether agent is active
        if (!agent.isEnabled()) {
            throw new BadRequestException("Agent is disabled"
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
