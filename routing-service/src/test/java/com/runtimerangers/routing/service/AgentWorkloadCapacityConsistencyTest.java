
package com.runtimerangers.routing.service;

import com.runtimerangers.routing.client.TicketWorkloadClient;
import com.runtimerangers.routing.dto.AgentCapacityWorkloadResponse;
import com.runtimerangers.routing.dto.AgentWorkloadResponse;
import com.runtimerangers.routing.entity.AgentCapacity;
import com.runtimerangers.routing.repository.AgentCapacityRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AgentWorkloadCapacityConsistencyTest {

    private AgentCapacityRepository repository;
    private TicketWorkloadClient client;
    private AgentWorkloadService service;

    @BeforeEach
    void setUp() {
        repository = mock(AgentCapacityRepository.class);
        client = mock(TicketWorkloadClient.class);

        service = new AgentWorkloadService(repository, client);
    }

    private AgentCapacity capacity(int maxCapacity) {
        AgentCapacity capacity = new AgentCapacity();
        capacity.setAgentId(1L);
        capacity.setMaxActive(maxCapacity);
        return capacity;
    }

    private AgentWorkloadResponse workload(
            long activeTickets,
            int maxCapacity
    ) {
        long freeSlots = Math.max(
                0L,
                maxCapacity - activeTickets
        );

        return new AgentWorkloadResponse(
                1L,
                "Agent One",
                activeTickets,
                maxCapacity,
                freeSlots,
                freeSlots > 0
        );
    }

    private AgentCapacityWorkloadResponse execute(
            int capacity,
            long activeTickets
    ) {
        when(repository.findAll())
                .thenReturn(List.of(capacity(capacity)));

        when(client.getWorkloads(anyList(), anyString()))
                .thenReturn(List.of(workload(
                        activeTickets,
                        capacity
                )));

        return service.getAgentWorkloads("Bearer test").get(0);
    }

    @Test
    void shouldCalculateCorrectFreeSlots() {

        AgentCapacityWorkloadResponse result =
                execute(5, 2);

        assertEquals(5, result.maxCapacity());
        assertEquals(2, result.activeTickets());
        assertEquals(3, result.freeSlots());
        assertTrue(result.available());
    }

    @Test
    void shouldRejectAssignmentWhenCapacityIsZero() {

        AgentCapacityWorkloadResponse result =
                execute(0, 0);

        assertEquals(0, result.freeSlots());
        assertFalse(result.available());
    }

    @Test
    void shouldMarkAgentUnavailableAtFullCapacity() {

        AgentCapacityWorkloadResponse result =
                execute(5, 5);

        assertEquals(0, result.freeSlots());
        assertFalse(result.available());
    }

    @Test
    void shouldNeverReturnNegativeFreeSlots() {

        AgentCapacityWorkloadResponse result =
                execute(5, 7);

        assertEquals(0, result.freeSlots());
        assertFalse(result.available());
    }

    @Test
    void shouldSupportAgentWithNoActiveTickets() {

        AgentCapacityWorkloadResponse result =
                execute(5, 0);

        assertEquals(5, result.freeSlots());
        assertTrue(result.available());
    }

    @Test
    void shouldRejectCapacityMismatch() {

        when(repository.findAll())
                .thenReturn(List.of(capacity(5)));

        when(client.getWorkloads(anyList(), anyString()))
                .thenReturn(List.of(workload(2, 8)));

        assertThrows(
                IllegalStateException.class,
                () -> service.getAgentWorkloads("Bearer test")
        );
    }

    @Test
    void shouldRejectMissingWorkload() {

        when(repository.findAll())
                .thenReturn(List.of(capacity(5)));

        when(client.getWorkloads(anyList(), anyString()))
                .thenReturn(List.of());

        assertThrows(
                IllegalStateException.class,
                () -> service.getAgentWorkloads("Bearer test")
        );
    }
}
