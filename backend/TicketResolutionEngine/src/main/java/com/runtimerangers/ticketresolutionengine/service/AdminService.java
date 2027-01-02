
package com.runtimerangers.ticketresolutionengine.service;

import com.runtimerangers.ticketresolutionengine.dto.request.AgentCapacityUpdateRequest;
import com.runtimerangers.ticketresolutionengine.dto.request.AssignmentRequest;
import com.runtimerangers.ticketresolutionengine.dto.request.UpdateUserRoleRequest;
import com.runtimerangers.ticketresolutionengine.dto.response.AgentTicketResponse;
import com.runtimerangers.ticketresolutionengine.dto.response.AgentWorkloadResponse;
import com.runtimerangers.ticketresolutionengine.dto.response.RoutingRetryResponse;
import com.runtimerangers.ticketresolutionengine.dto.response.UserRoleResponse;
import com.runtimerangers.ticketresolutionengine.dto.response.UserSummaryResponse;
import com.runtimerangers.ticketresolutionengine.entity.Ticket;
import com.runtimerangers.ticketresolutionengine.entity.User;
import com.runtimerangers.ticketresolutionengine.enums.Role;
import com.runtimerangers.ticketresolutionengine.enums.TicketStatus;
import com.runtimerangers.ticketresolutionengine.exception.BadRequestException;
import com.runtimerangers.ticketresolutionengine.exception.ConflictException;
import com.runtimerangers.ticketresolutionengine.exception.ResourceNotFoundException;
import com.runtimerangers.ticketresolutionengine.repository.TicketRepository;
import com.runtimerangers.ticketresolutionengine.repository.UserRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class AdminService {

    private final TicketRepository ticketRepository;
    private final UserRepository userRepository;
    private final TicketOutboxService ticketOutboxService;

    public AdminService(
            TicketRepository ticketRepository,
            UserRepository userRepository,
            TicketOutboxService ticketOutboxService
    ) {
        this.ticketRepository = ticketRepository;
        this.userRepository = userRepository;
        this.ticketOutboxService = ticketOutboxService;
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public Page<UserSummaryResponse> getUsers(
            String search,
            Role role,
            Boolean enabled,
            Pageable pageable
    ) {
        return userRepository.searchUsers(search.trim(), role, enabled, pageable)
                .map(user -> new UserSummaryResponse(
                        user.getId(),
                        user.getUsername(),
                        user.getEmail(),
                        user.getRole(),
                        user.isEnabled()
                ));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public void verifyAgent(Long agentId) {

        User agent = userRepository.findByIdAndRole(
                        agentId,
                        Role.AGENT
                )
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
            Long userId,
            UpdateUserRoleRequest request
    ) {
        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found")
                );

        user.setRole(request.role());
        userRepository.save(user);

        return new UserRoleResponse(
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getRole()
        );
    }

    /*
     * Manual assignment is serialized on the ticket row with automatic routing.
     * Agent row is also locked to protect capacity checks.
     */
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public AgentTicketResponse assignTicket(AssignmentRequest request) {

        Ticket ticket = ticketRepository.findByIdForUpdate(
                        request.getTicketId()
                )
                .orElseThrow(() ->
                        new ResourceNotFoundException("Ticket not found")
                );

        User agent = userRepository.findByIdAndRoleForUpdate(
                        request.getAssigneeId(),
                        Role.AGENT
                )
                .orElseThrow(() ->
                        new ResourceNotFoundException("Agent not found")
                );

        if (!agent.isEnabled()) {
            throw new BadRequestException("Agent is disabled");
        }

        // -----------------------------------------
        // AGENT CAPACITY GUARD
        // -----------------------------------------

        List<TicketStatus> activeStatuses = List.of(
                TicketStatus.ASSIGNED,
                TicketStatus.IN_PROGRESS
        );

        long activeTickets =
                ticketRepository.countByAssignedAgent_IdAndStatusIn(
                        agent.getId(),
                        activeStatuses
                );

        // Exclude current ticket if it is already
        // assigned to this same agent and is active.
        if (ticket.getAssignedAgent() != null
                && ticket.getAssignedAgent().getId().equals(agent.getId())
                && activeStatuses.contains(ticket.getStatus())) {

            activeTickets--;
        }

        if (activeTickets >= agent.getMaxCapacity()) {
            throw new BadRequestException(
                    "Agent has reached maximum ticket capacity"
            );
        }

        // -----------------------------------------
        // ASSIGN TICKET
        // -----------------------------------------

        ticket.setAssignedAgent(agent);
        ticket.setStatus(TicketStatus.ASSIGNED);
        ticket.setAssignmentFailureReason(null);
        ticket.setRoutingRetryPending(false);
        ticket.setActiveRoutingEventId(null);

        Ticket savedTicket = ticketRepository.save(ticket);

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

    /**
     * Queues a new automatic routing attempt for an eligible OPEN, unassigned ticket.
     */
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public RoutingRetryResponse retryRouting(Long ticketId) {
        if (ticketId == null || ticketId <= 0) {
            throw new BadRequestException("Ticket ID must be positive");
        }

        Ticket ticket = ticketRepository.findByIdForUpdate(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found"));

        if (ticket.getStatus() != TicketStatus.OPEN || ticket.getAssignedAgent() != null) {
            throw new ConflictException("Only OPEN and unassigned tickets can be retried for routing");
        }

        if (ticket.isRoutingRetryPending()) {
            throw new ConflictException("A routing retry is already pending for this ticket");
        }

        UUID retryEventId = ticketOutboxService.saveTicketCreatedRetryEvent(ticket);
        ticket.setRoutingRetryPending(true);
        ticket.setActiveRoutingEventId(retryEventId);
        ticketRepository.save(ticket);

        return new RoutingRetryResponse(
                ticket.getId(),
                ticket.getTicketCode(),
                ticket.getStatus(),
                null,
                true,
                retryEventId,
                true,
                ticket.getAssignmentFailureReason()
        );
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public List<AgentWorkloadResponse> getAgentWorkload() {

        List<TicketStatus> activeStatuses = List.of(
                TicketStatus.ASSIGNED,
                TicketStatus.IN_PROGRESS
        );

        return userRepository.findAllByRoleAndEnabledTrue(Role.AGENT)
                .stream()
                .map(agent -> toWorkloadResponse(agent, activeStatuses))
                .toList();
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'ROUTING_SERVICE')")
    @Transactional(readOnly = true)
    public List<AgentWorkloadResponse> getAgentWorkloadByIds(
            List<Long> agentIds
    ) {

        List<TicketStatus> activeStatuses = List.of(
                TicketStatus.ASSIGNED,
                TicketStatus.IN_PROGRESS
        );

        return userRepository.findAllByIdInAndRoleAndEnabledTrue(
                        agentIds.stream().distinct().toList(),
                        Role.AGENT
                )
                .stream()
                .map(agent -> toWorkloadResponse(agent, activeStatuses))
                .toList();
    }

    private AgentWorkloadResponse toWorkloadResponse(
            User agent,
            List<TicketStatus> activeStatuses
    ) {

        long activeTickets =
                ticketRepository.countByAssignedAgent_IdAndStatusIn(
                        agent.getId(),
                        activeStatuses
                );

        int maxCapacity = agent.getMaxCapacity();

        long freeSlots = Math.max(
                0L,
                maxCapacity - activeTickets
        );

        return new AgentWorkloadResponse(
                agent.getId(),
                agent.getUsername(),
                activeTickets,
                maxCapacity,
                freeSlots,
                freeSlots > 0
        );
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public void updateAgentCapacity(
            Long agentId,
            AgentCapacityUpdateRequest request
    ) {

        User agent = userRepository.findByIdAndRoleForUpdate(
                        agentId,
                        Role.AGENT
                )
                .orElseThrow(() ->
                        new ResourceNotFoundException("Agent not found")
                );

        if (!agent.isEnabled()) {
            throw new BadRequestException("Agent is disabled");
        }

        agent.setMaxCapacity(request.maxCapacity());

        userRepository.save(agent);
    }
}
