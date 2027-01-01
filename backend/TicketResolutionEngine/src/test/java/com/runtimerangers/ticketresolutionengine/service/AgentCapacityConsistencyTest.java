
package com.runtimerangers.ticketresolutionengine.service;

import com.runtimerangers.ticketresolutionengine.dto.request.AgentCapacityUpdateRequest;
import com.runtimerangers.ticketresolutionengine.dto.request.AssignmentRequest;
import com.runtimerangers.ticketresolutionengine.entity.Ticket;
import com.runtimerangers.ticketresolutionengine.entity.User;
import com.runtimerangers.ticketresolutionengine.enums.Role;
import com.runtimerangers.ticketresolutionengine.enums.TicketStatus;
import com.runtimerangers.ticketresolutionengine.exception.BadRequestException;
import com.runtimerangers.ticketresolutionengine.repository.TicketRepository;
import com.runtimerangers.ticketresolutionengine.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AgentCapacityConsistencyTest {

    private UserRepository userRepository;
    private TicketRepository ticketRepository;
    private AdminService adminService;

    private User agent;

    @BeforeEach
    void setUp() {

        userRepository = mock(UserRepository.class);
        ticketRepository = mock(TicketRepository.class);

        adminService = new AdminService(
                ticketRepository,
                userRepository
        );

        agent = User.builder()
                .id(10L)
                .username("agent")
                .role(Role.AGENT)
                .enabled(true)
                .maxCapacity(5)
                .build();
    }

    @Test
    void shouldUpdateAuthoritativeCapacity() {

        when(userRepository.findByIdAndRoleForUpdate(10L, Role.AGENT))
                .thenReturn(Optional.of(agent));

        adminService.updateAgentCapacity(
                10L,
                new AgentCapacityUpdateRequest(8)
        );

        assertEquals(8, agent.getMaxCapacity());

        verify(userRepository).save(agent);
    }

    @Test
    void shouldAllowZeroCapacity() {

        when(userRepository.findByIdAndRoleForUpdate(10L, Role.AGENT))
                .thenReturn(Optional.of(agent));

        adminService.updateAgentCapacity(
                10L,
                new AgentCapacityUpdateRequest(0)
        );

        assertEquals(0, agent.getMaxCapacity());
    }

    @Test
    void shouldRejectAssignmentWhenAgentIsFull() {

        Ticket ticket = new Ticket(
                "Test ticket",
                "Test description",
                null,
                null,
                null
        );

        ticket.setId(100L);
        ticket.setStatus(TicketStatus.OPEN);

        when(ticketRepository.findByIdForUpdate(100L))
                .thenReturn(Optional.of(ticket));

        when(userRepository.findByIdAndRoleForUpdate(10L, Role.AGENT))
                .thenReturn(Optional.of(agent));

        when(ticketRepository.countByAssignedAgent_IdAndStatusIn(
                eq(10L),
                anyCollection()
        )).thenReturn(5L);

        assertThrows(
                BadRequestException.class,
                () -> adminService.assignTicket(
                        new AssignmentRequest(100L, 10L)
                )
        );

        verify(ticketRepository, never()).save(any(Ticket.class));
    }

    @Test
    void shouldRejectAssignmentWhenCapacityIsZero() {

        agent.setMaxCapacity(0);

        Ticket ticket = new Ticket(
                "Test ticket",
                "Test description",
                null,
                null,
                null
        );

        ticket.setId(101L);
        ticket.setStatus(TicketStatus.OPEN);

        when(ticketRepository.findByIdForUpdate(101L))
                .thenReturn(Optional.of(ticket));

        when(userRepository.findByIdAndRoleForUpdate(10L, Role.AGENT))
                .thenReturn(Optional.of(agent));

        when(ticketRepository.countByAssignedAgent_IdAndStatusIn(
                eq(10L),
                anyCollection()
        )).thenReturn(0L);

        assertThrows(
                BadRequestException.class,
                () -> adminService.assignTicket(
                        new AssignmentRequest(101L, 10L)
                )
        );

        verify(ticketRepository, never()).save(any(Ticket.class));
    }

    @Test
    void shouldAllowReassignmentOfAlreadyAssignedTicketToSameAgent() {

        Ticket ticket = new Ticket(
                "Existing ticket",
                "Existing description",
                null,
                null,
                null
        );

        ticket.setId(102L);
        ticket.setAssignedAgent(agent);
        ticket.setStatus(TicketStatus.ASSIGNED);

        when(ticketRepository.findByIdForUpdate(102L))
                .thenReturn(Optional.of(ticket));

        when(userRepository.findByIdAndRoleForUpdate(10L, Role.AGENT))
                .thenReturn(Optional.of(agent));

        when(ticketRepository.countByAssignedAgent_IdAndStatusIn(
                eq(10L),
                anyCollection()
        )).thenReturn(5L);

        var response = adminService.assignTicket(
                new AssignmentRequest(102L, 10L)
        );

        assertEquals(TicketStatus.ASSIGNED, response.status());

        verify(ticketRepository).save(ticket);
    }

    @Test
    void shouldLockAgentBeforeCapacityCheck() {

        when(userRepository.findByIdAndRoleForUpdate(10L, Role.AGENT))
                .thenReturn(Optional.of(agent));

        adminService.updateAgentCapacity(
                10L,
                new AgentCapacityUpdateRequest(6)
        );

        verify(userRepository).findByIdAndRoleForUpdate(
                10L,
                Role.AGENT
        );
    }
}
