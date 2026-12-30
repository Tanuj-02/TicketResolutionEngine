package com.runtimerangers.routing.service;

import com.runtimerangers.routing.client.TicketWorkloadClient;
import com.runtimerangers.routing.dto.AgentWorkloadResponse;
import com.runtimerangers.routing.entity.AgentCapacity;
import com.runtimerangers.routing.repository.AgentCapacityRepository;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

class AgentWorkloadServiceTest {

    @Test
    void splitsLargeWorkloadLookupIntoRequestsOfAtMostOneHundredAgents() {
        var repository = mock(AgentCapacityRepository.class);
        var client = mock(TicketWorkloadClient.class);
        var capacities = new ArrayList<AgentCapacity>();
        for (long id = 1; id <= 101; id++) {
            var capacity = new AgentCapacity();
            capacity.setAgentId(id);
            capacity.setMaxActive(3);
            capacities.add(capacity);
        }
        when(repository.findAll()).thenReturn(capacities);
        when(client.getWorkloads(anyList())).thenAnswer(call -> {
            List<Long> ids = call.getArgument(0);
            return ids.stream().map(id -> new AgentWorkloadResponse(id, "Agent " + id, 1)).toList();
        });

        var rows = new AgentWorkloadService(repository, client).getAgentWorkloads();

        assertEquals(101, rows.size());
        assertEquals(2, rows.getFirst().freeSlots());
        verify(client).getWorkloads(argThat(ids -> ids.size() == 100));
        verify(client).getWorkloads(argThat(ids -> ids.size() == 1));
    }
}
