package com.runtimerangers.ticketresolutionengine.service;

import com.runtimerangers.ticketresolutionengine.dto.response.RoutingRetryResponse;
import com.runtimerangers.ticketresolutionengine.dto.response.TicketResponse;
import com.runtimerangers.ticketresolutionengine.entity.Ticket;
import com.runtimerangers.ticketresolutionengine.entity.TicketCategory;
import com.runtimerangers.ticketresolutionengine.entity.User;
import com.runtimerangers.ticketresolutionengine.enums.AssignmentFailureReason;
import com.runtimerangers.ticketresolutionengine.enums.Priority;
import com.runtimerangers.ticketresolutionengine.enums.Role;
import com.runtimerangers.ticketresolutionengine.enums.TicketStatus;
import com.runtimerangers.ticketresolutionengine.event.RoutingDecided;
import com.runtimerangers.ticketresolutionengine.event.RoutingOutcome;
import com.runtimerangers.ticketresolutionengine.mapper.TicketMapper;
import com.runtimerangers.ticketresolutionengine.repository.OutboxEventRepository;
import com.runtimerangers.ticketresolutionengine.repository.ProcessedRoutingEventRepository;
import com.runtimerangers.ticketresolutionengine.repository.TicketRepository;
import com.runtimerangers.ticketresolutionengine.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RoutingFailureReasonExposureTest {

    @Mock
    private TicketRepository ticketRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @Mock
    private ProcessedRoutingEventRepository processedRoutingEventRepository;

    private final TicketMapper ticketMapper = new TicketMapper();

    @Test
    void failureReasonIsPreservedOnRetryAndExposedInTicketResponse() {
        TicketOutboxService outboxService = new TicketOutboxService(outboxEventRepository, new ObjectMapper());
        ReflectionTestUtils.setField(outboxService, "topic", "ticket.created");

        AdminService adminService = new AdminService(ticketRepository, userRepository, outboxService);

        Ticket ticket = createOpenTicket(AssignmentFailureReason.NO_SKILL_MATCH);
        when(ticketRepository.findByIdForUpdate(42L)).thenReturn(Optional.of(ticket));
        when(ticketRepository.save(any(Ticket.class))).thenAnswer(inv -> inv.getArgument(0));

        RoutingRetryResponse retryResponse = adminService.retryRouting(42L);
        TicketResponse ticketResponse = ticketMapper.toResponse(ticket);

        assertEquals(AssignmentFailureReason.NO_SKILL_MATCH, retryResponse.assignmentFailureReason());
        assertEquals(AssignmentFailureReason.NO_SKILL_MATCH, ticketResponse.assignmentFailureReason());
    }

    @Test
    void newRoutingFailureUpdatesReasonAndSuccessClearsIt() {
        RoutingDecisionService decisionService = new RoutingDecisionService(
                ticketRepository, userRepository, processedRoutingEventRepository
        );

        Ticket ticket = createOpenTicket(AssignmentFailureReason.NO_SKILL_MATCH);
        ticket.setRoutingRetryPending(true);
        ticket.setActiveRoutingEventId(UUID.randomUUID());

        User agent = User.builder()
                .id(17L)
                .username("agent17")
                .email("agent17@test.com")
                .password("p")
                .role(Role.AGENT)
                .enabled(true)
                .maxCapacity(5)
                .build();

        when(processedRoutingEventRepository.findById(any(UUID.class))).thenReturn(Optional.empty());
        when(ticketRepository.findByIdForUpdate(42L)).thenReturn(Optional.of(ticket));
        when(ticketRepository.save(any(Ticket.class))).thenAnswer(inv -> inv.getArgument(0));

        // 1. New failure overwrites previous failure reason
        decisionService.applyDecision(new RoutingDecided(
                UUID.randomUUID(), 42L, RoutingOutcome.AT_CAPACITY, null, Instant.parse("2026-12-30T10:00:00Z")
        ));
        assertEquals(
                AssignmentFailureReason.ALL_AGENTS_AT_CAPACITY,
                ticketMapper.toResponse(ticket).assignmentFailureReason()
        );

        // 2. Subsequent SELECTED success clears failure reason
        when(userRepository.findByIdAndRoleForUpdate(17L, Role.AGENT)).thenReturn(Optional.of(agent));
        when(ticketRepository.countByAssignedAgent_IdAndStatusIn(
                eq(17L), eq(List.of(TicketStatus.ASSIGNED, TicketStatus.IN_PROGRESS))
        )).thenReturn(1L);

        decisionService.applyDecision(new RoutingDecided(
                UUID.randomUUID(), 42L, RoutingOutcome.SELECTED, 17L, Instant.parse("2026-12-30T10:05:00Z")
        ));

        TicketResponse finalResponse = ticketMapper.toResponse(ticket);
        assertEquals(TicketStatus.ASSIGNED, finalResponse.status());
        assertEquals(17L, finalResponse.assignedAgentId());
        assertNull(finalResponse.assignmentFailureReason());
    }

    private Ticket createOpenTicket(AssignmentFailureReason initialReason) {
        Ticket ticket = new Ticket(
                "VPN failed",
                "Cannot connect",
                new TicketCategory(5L, "Network", "Net"),
                Priority.HIGH,
                User.builder().id(10L).username("emp10").build()
        );
        ticket.setId(42L);
        ticket.setTicketCode("IT-42");
        ticket.setStatus(TicketStatus.OPEN);
        ticket.setAssignmentFailureReason(initialReason);
        return ticket;
    }
}
