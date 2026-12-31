package com.runtimerangers.ticketresolutionengine.service;

import com.runtimerangers.ticketresolutionengine.entity.ProcessedRoutingEvent;
import com.runtimerangers.ticketresolutionengine.entity.Ticket;
import com.runtimerangers.ticketresolutionengine.entity.User;
import com.runtimerangers.ticketresolutionengine.enums.AssignmentFailureReason;
import com.runtimerangers.ticketresolutionengine.enums.Role;
import com.runtimerangers.ticketresolutionengine.enums.TicketStatus;
import com.runtimerangers.ticketresolutionengine.event.RoutingDecided;
import com.runtimerangers.ticketresolutionengine.event.RoutingOutcome;
import com.runtimerangers.ticketresolutionengine.repository.ProcessedRoutingEventRepository;
import com.runtimerangers.ticketresolutionengine.repository.TicketRepository;
import com.runtimerangers.ticketresolutionengine.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class RoutingDecisionService {

    private static final List<TicketStatus> ACTIVE_STATUSES = List.of(
            TicketStatus.ASSIGNED,
            TicketStatus.IN_PROGRESS
    );

    private final TicketRepository ticketRepository;
    private final UserRepository userRepository;
    private final ProcessedRoutingEventRepository processedEventRepository;

    public RoutingDecisionService(
            TicketRepository ticketRepository,
            UserRepository userRepository,
            ProcessedRoutingEventRepository processedEventRepository
    ) {
        this.ticketRepository = ticketRepository;
        this.userRepository = userRepository;
        this.processedEventRepository = processedEventRepository;
    }

    /**
     * Applies one routing decision atomically.
     * READ_COMMITTED ensures the workload query sees a prior assignment after
     * this transaction obtains the agent row lock.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void applyDecision(RoutingDecided event) {
        validateEvent(event);

        // Fast duplicate check. The event ID is also protected by a DB primary key.
        if (isAlreadyProcessed(event)) {
            return;
        }

        // Lock the ticket so manual assignment and routing cannot update it at once.
        Optional<Ticket> ticketOptional = ticketRepository.findByIdForUpdate(event.ticketId());
        if (ticketOptional.isEmpty()) {
            saveProcessed(event, "TICKET_NOT_FOUND");
            return;
        }

        // Recheck after obtaining the ticket lock. This handles two concurrent
        // deliveries of the same event for the same ticket.
        if (isAlreadyProcessed(event)) {
            return;
        }

        Ticket ticket = ticketOptional.get();

        // A manual assignment that won the ticket lock must never be overwritten.
        if (ticket.getAssignedAgent() != null) {
            clearPendingRetry(ticket, false);
            saveProcessed(event, "MANUAL_ASSIGNMENT_PRESERVED");
            return;
        }

        // Only a newly created, still-open ticket can receive an automatic assignment.
        if (ticket.getStatus() != TicketStatus.OPEN) {
            clearPendingRetry(ticket, false);
            saveProcessed(event, "TICKET_NOT_OPEN");
            return;
        }

        if (event.outcome() != RoutingOutcome.SELECTED) {
            persistUnassignedReason(ticket, mapFailureReason(event.outcome()));
            saveProcessed(event, "UNASSIGNED_" + event.outcome().name());
            return;
        }

        applySelectedAgent(ticket, event);
    }

    private void applySelectedAgent(Ticket ticket, RoutingDecided event) {
        Long agentId = event.selectedAgentId();

        // Lock the agent row. Concurrent routing decisions for the same agent
        // will serialize before checking active workload and capacity.
        Optional<User> agentOptional = userRepository.findByIdAndRoleForUpdate(
                agentId,
                Role.AGENT
        );

        if (agentOptional.isEmpty()) {
            persistUnassignedReason(ticket, AssignmentFailureReason.AGENT_NOT_FOUND);
            saveProcessed(event, "UNASSIGNED_AGENT_NOT_FOUND");
            return;
        }

        User agent = agentOptional.get();

        if (!agent.isEnabled()) {
            persistUnassignedReason(ticket, AssignmentFailureReason.AGENT_DISABLED);
            saveProcessed(event, "UNASSIGNED_AGENT_DISABLED");
            return;
        }

        // Current Ticket Service source of capacity is User.maxCapacity.
        // Coordinate with Naman if the final contract moves authoritative capacity
        // to Routing Service; do not silently treat two capacity stores as identical.
        Integer capacity = agent.getMaxCapacity();
        long activeWorkload = ticketRepository.countByAssignedAgent_IdAndStatusIn(
                agent.getId(),
                ACTIVE_STATUSES
        );

        if (capacity == null || capacity <= 0 || activeWorkload >= capacity) {
            persistUnassignedReason(ticket, AssignmentFailureReason.AGENT_AT_CAPACITY);
            saveProcessed(event, "UNASSIGNED_AGENT_AT_CAPACITY");
            return;
        }

        ticket.setAssignedAgent(agent);
        ticket.setStatus(TicketStatus.ASSIGNED);
        ticket.setAssignmentFailureReason(null);
        ticket.setRoutingRetryPending(false);
        ticket.setActiveRoutingEventId(null);
        ticketRepository.save(ticket);

        saveProcessed(event, "AUTO_ASSIGNED_" + agent.getId());
    }

    private void persistUnassignedReason(
            Ticket ticket,
            AssignmentFailureReason reason
    ) {
        ticket.setStatus(TicketStatus.OPEN);
        ticket.setAssignedAgent(null);
        ticket.setAssignmentFailureReason(reason);
        ticket.setRoutingRetryPending(false);
        ticket.setActiveRoutingEventId(null);
        ticketRepository.save(ticket);
    }

    private void clearPendingRetry(Ticket ticket, boolean forceSave) {
        if (ticket.isRoutingRetryPending() || ticket.getActiveRoutingEventId() != null) {
            ticket.setRoutingRetryPending(false);
            ticket.setActiveRoutingEventId(null);
            ticketRepository.save(ticket);
        } else if (forceSave) {
            ticketRepository.save(ticket);
        }
    }

    private AssignmentFailureReason mapFailureReason(RoutingOutcome outcome) {
        return switch (outcome) {
            case CATEGORY_UNMAPPED -> AssignmentFailureReason.CATEGORY_UNMAPPED;
            case NO_SKILL_MATCH -> AssignmentFailureReason.NO_SKILL_MATCH;
            case OFF_SHIFT -> AssignmentFailureReason.NO_AGENT_ON_SHIFT;
            case AT_CAPACITY -> AssignmentFailureReason.ALL_AGENTS_AT_CAPACITY;
            case SELECTED -> throw new IllegalArgumentException(
                    "SELECTED cannot be mapped to an unassigned failure reason"
            );
        };
    }

    private boolean isAlreadyProcessed(RoutingDecided event) {
        return processedEventRepository.findById(event.eventId())
                .map(existing -> {
                    if (!existing.getTicketId().equals(event.ticketId())) {
                        throw new IllegalStateException(
                                "routing.decided eventId was reused for another ticket"
                        );
                    }
                    return true;
                })
                .orElse(false);
    }

    private void saveProcessed(RoutingDecided event, String result) {
        processedEventRepository.saveAndFlush(
                new ProcessedRoutingEvent(
                        event.eventId(),
                        event.ticketId(),
                        event.outcome().name(),
                        result
                )
        );
    }

    private void validateEvent(RoutingDecided event) {
        if (event == null) {
            throw new IllegalArgumentException("routing.decided event is required");
        }
        // RoutingDecided record validates its fields when deserialized/constructed.
    }
}
