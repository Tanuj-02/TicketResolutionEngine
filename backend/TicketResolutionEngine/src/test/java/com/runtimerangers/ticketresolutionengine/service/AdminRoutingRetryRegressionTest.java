package com.runtimerangers.ticketresolutionengine.service;

import com.runtimerangers.ticketresolutionengine.entity.Ticket;
import com.runtimerangers.ticketresolutionengine.entity.TicketCategory;
import com.runtimerangers.ticketresolutionengine.entity.User;
import com.runtimerangers.ticketresolutionengine.enums.Priority;
import com.runtimerangers.ticketresolutionengine.enums.TicketStatus;
import com.runtimerangers.ticketresolutionengine.exception.BadRequestException;
import com.runtimerangers.ticketresolutionengine.exception.ConflictException;
import com.runtimerangers.ticketresolutionengine.exception.ResourceNotFoundException;
import com.runtimerangers.ticketresolutionengine.repository.OutboxEventRepository;
import com.runtimerangers.ticketresolutionengine.repository.TicketRepository;
import com.runtimerangers.ticketresolutionengine.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.ObjectMapper;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminRoutingRetryRegressionTest {

    @Mock
    private TicketRepository ticketRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private OutboxEventRepository outboxEventRepository;

    private AdminService adminService() {
        TicketOutboxService outboxService = new TicketOutboxService(outboxEventRepository, new ObjectMapper());
        ReflectionTestUtils.setField(outboxService, "topic", "ticket.created");
        return new AdminService(ticketRepository, userRepository, outboxService);
    }

    @Test
    void retryRouting_missingTicketThrowsResourceNotFound() {
        when(ticketRepository.findByIdForUpdate(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> adminService().retryRouting(999L));
        verifyNoInteractions(outboxEventRepository);
    }

    @Test
    void retryRouting_invalidTicketIdThrowsBadRequest() {
        assertThrows(BadRequestException.class, () -> adminService().retryRouting(0L));
        assertThrows(BadRequestException.class, () -> adminService().retryRouting(null));
        verifyNoInteractions(ticketRepository, outboxEventRepository);
    }

    @Test
    void retryRouting_assignedTicketThrowsConflict() {
        Ticket ticket = ticketWithStatus(TicketStatus.ASSIGNED);
        ticket.setAssignedAgent(User.builder().id(17L).build());
        when(ticketRepository.findByIdForUpdate(42L)).thenReturn(Optional.of(ticket));

        assertThrows(ConflictException.class, () -> adminService().retryRouting(42L));
        verifyNoInteractions(outboxEventRepository);
    }

    @Test
    void retryRouting_inProgressTicketThrowsConflict() {
        Ticket ticket = ticketWithStatus(TicketStatus.IN_PROGRESS);
        ticket.setAssignedAgent(User.builder().id(17L).build());
        when(ticketRepository.findByIdForUpdate(42L)).thenReturn(Optional.of(ticket));

        assertThrows(ConflictException.class, () -> adminService().retryRouting(42L));
        verifyNoInteractions(outboxEventRepository);
    }

    @Test
    void retryRouting_resolvedAndClosedTicketsThrowConflict() {
        Ticket resolved = ticketWithStatus(TicketStatus.RESOLVED);
        when(ticketRepository.findByIdForUpdate(42L)).thenReturn(Optional.of(resolved));
        assertThrows(ConflictException.class, () -> adminService().retryRouting(42L));

        Ticket closed = ticketWithStatus(TicketStatus.CLOSED);
        when(ticketRepository.findByIdForUpdate(43L)).thenReturn(Optional.of(closed));
        assertThrows(ConflictException.class, () -> adminService().retryRouting(43L));

        verifyNoInteractions(outboxEventRepository);
    }

    private Ticket ticketWithStatus(TicketStatus status) {
        Ticket ticket = new Ticket(
                "VPN failed",
                "Cannot connect",
                new TicketCategory(5L, "Network", "Net"),
                Priority.HIGH,
                User.builder().id(10L).build()
        );
        ticket.setId(42L);
        ticket.setTicketCode("IT-42");
        ticket.setStatus(status);
        return ticket;
    }
}
