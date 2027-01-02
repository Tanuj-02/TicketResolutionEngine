package com.runtimerangers.ticketresolutionengine.service;

import com.runtimerangers.ticketresolutionengine.dto.response.RoutingRetryResponse;
import com.runtimerangers.ticketresolutionengine.entity.Ticket;
import com.runtimerangers.ticketresolutionengine.entity.TicketCategory;
import com.runtimerangers.ticketresolutionengine.entity.User;
import com.runtimerangers.ticketresolutionengine.enums.AssignmentFailureReason;
import com.runtimerangers.ticketresolutionengine.enums.Priority;
import com.runtimerangers.ticketresolutionengine.enums.TicketStatus;
import com.runtimerangers.ticketresolutionengine.event.RoutingDecided;
import com.runtimerangers.ticketresolutionengine.event.RoutingOutcome;
import com.runtimerangers.ticketresolutionengine.exception.ConflictException;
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
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminRoutingRetryConcurrencyTest {

    @Mock
    private TicketRepository ticketRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @Mock
    private ProcessedRoutingEventRepository processedRoutingEventRepository;

    @Test
    void duplicateAndConcurrentRetriesWhilePending_throwConflictAndDoNotCreateSecondEvent() {
        TicketOutboxService outboxService = new TicketOutboxService(outboxEventRepository, new ObjectMapper());
        ReflectionTestUtils.setField(outboxService, "topic", "ticket.created");

        AdminService adminService = new AdminService(ticketRepository, userRepository, outboxService);

        Ticket ticket = new Ticket(
                "VPN failed",
                "Cannot connect",
                new TicketCategory(5L, "Network", "Net"),
                Priority.HIGH,
                User.builder().id(10L).build()
        );
        ticket.setId(42L);
        ticket.setTicketCode("IT-42");
        ticket.setStatus(TicketStatus.OPEN);

        when(ticketRepository.findByIdForUpdate(42L)).thenReturn(Optional.of(ticket));
        when(ticketRepository.save(any(Ticket.class))).thenAnswer(inv -> inv.getArgument(0));

        RoutingRetryResponse first = adminService.retryRouting(42L);
        assertTrue(first.routingRetryPending());
        assertTrue(ticket.isRoutingRetryPending());

        // Second request (double-click or concurrent admin) sees pending state under lock
        assertThrows(ConflictException.class, () -> adminService.retryRouting(42L));

        verify(ticketRepository, times(2)).findByIdForUpdate(42L);
        verify(outboxEventRepository, times(1)).save(any());
    }

    @Test
    void completedFailureClearsPendingStateAndPermitsLaterIntentionalRetryWithNewEventId() {
        TicketOutboxService outboxService = new TicketOutboxService(outboxEventRepository, new ObjectMapper());
        ReflectionTestUtils.setField(outboxService, "topic", "ticket.created");

        AdminService adminService = new AdminService(ticketRepository, userRepository, outboxService);
        RoutingDecisionService decisionService = new RoutingDecisionService(
                ticketRepository, userRepository, processedRoutingEventRepository
        );

        Ticket ticket = new Ticket(
                "VPN failed",
                "Cannot connect",
                new TicketCategory(5L, "Network", "Net"),
                Priority.HIGH,
                User.builder().id(10L).build()
        );
        ticket.setId(42L);
        ticket.setTicketCode("IT-42");
        ticket.setStatus(TicketStatus.OPEN);
        ticket.setAssignmentFailureReason(AssignmentFailureReason.NO_SKILL_MATCH);

        when(ticketRepository.findByIdForUpdate(42L)).thenReturn(Optional.of(ticket));
        when(ticketRepository.save(any(Ticket.class))).thenAnswer(inv -> inv.getArgument(0));
        when(processedRoutingEventRepository.findById(any(UUID.class))).thenReturn(Optional.empty());

        RoutingRetryResponse retry1 = adminService.retryRouting(42L);
        assertTrue(ticket.isRoutingRetryPending());

        // Routing fails again (OFF_SHIFT)
        decisionService.applyDecision(new RoutingDecided(
                retry1.retryEventId(),
                42L,
                RoutingOutcome.OFF_SHIFT,
                null,
                Instant.parse("2026-12-30T10:00:00Z")
        ));

        assertFalse(ticket.isRoutingRetryPending());
        assertNull(ticket.getActiveRoutingEventId());
        assertEquals(AssignmentFailureReason.NO_AGENT_ON_SHIFT, ticket.getAssignmentFailureReason());

        // New intentional retry is now permitted with a distinct eventId
        RoutingRetryResponse retry2 = adminService.retryRouting(42L);
        assertNotEquals(retry1.retryEventId(), retry2.retryEventId());
        assertTrue(ticket.isRoutingRetryPending());
        verify(outboxEventRepository, times(2)).save(any());
    }
}
