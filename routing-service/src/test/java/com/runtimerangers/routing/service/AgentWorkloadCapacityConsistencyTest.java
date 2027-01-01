package com.runtimerangers.routing.service;

import com.runtimerangers.routing.client.TicketWorkloadClient;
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

    @Test
    void shouldReturnFreeSlotsForAvailableAgent() {
        AgentCapacity capacity = new AgentCapacity();
        capacity.setAgentId(1L);
        capacity.setMaxActive(5);

        when(repository.findAll()).thenReturn(List.of(capacity));

        when(client.getWorkloads(anyList(), anyString()))
                .thenReturn(List.of(
                        new AgentWorkloadResponse(
                                1L, "Agent One", 2, 5, 3, true
                        )
                ));

        var result = service.getAgentWorkloads("Bearer test");

        assertEquals(3, result.get(0).freeSlots());
        assertTrue(result.get(0).available());
    }

    @Test
    void shouldRejectCapacityMismatch() {
        AgentCapacity capacity = new AgentCapacity();
        capacity.setAgentId(1L);
        capacity.setMaxActive(5);

        when(repository.findAll()).thenReturn(List.of(capacity));

        when(client.getWorkloads(anyList(), anyString()))
                .thenReturn(List.of(
                        new AgentWorkloadResponse(
                                1L, "Agent One", 2, 8, 6, true
                        )
                ));

        assertThrows(
                IllegalStateException.class,
                () -> service.getAgentWorkloads("Bearer test")
        );
    }

    @Test
    void shouldMarkFullAgentUnavailable() {
        AgentCapacity capacity = new AgentCapacity();
        capacity.setAgentId(1L);
        capacity.setMaxActive(2);

        when(repository.findAll()).thenReturn(List.of(capacity));

        when(client.getWorkloads(anyList(), anyString()))
                .thenReturn(List.of(
                        new AgentWorkloadResponse(
                                1L, "Agent One", 2, 2, 0, false
                        )
                ));

        var result = service.getAgentWorkloads("Bearer test");

        assertEquals(0, result.get(0).freeSlots());
        assertFalse(result.get(0).available());
    }

    @Test
    void shouldSupportZeroWorkloadAgent() {
        AgentCapacity capacity = new AgentCapacity();
        capacity.setAgentId(1L);
        capacity.setMaxActive(5);

        when(repository.findAll()).thenReturn(List.of(capacity));

        when(client.getWorkloads(anyList(), anyString()))
                .thenReturn(List.of(
                        new AgentWorkloadResponse(
                                1L, "Agent One", 0, 5, 5, true
                        )
                ));

        var result = service.getAgentWorkloads("Bearer test");

        assertEquals(5, result.get(0).freeSlots());
    }
}