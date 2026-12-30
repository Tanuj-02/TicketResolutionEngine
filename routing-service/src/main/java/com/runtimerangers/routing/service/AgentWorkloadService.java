package com.runtimerangers.routing.service;

import com.runtimerangers.routing.client.TicketWorkloadClient;
import com.runtimerangers.routing.dto.AgentCapacityWorkloadResponse;
import com.runtimerangers.routing.dto.AgentWorkloadResponse;
import com.runtimerangers.routing.entity.AgentCapacity;
import com.runtimerangers.routing.repository.AgentCapacityRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.ArrayList;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AgentWorkloadService {

    private final AgentCapacityRepository capacityRepository;
    private final TicketWorkloadClient ticketWorkloadClient;

    public List<AgentCapacityWorkloadResponse> getAgentWorkloads() {
        List<AgentCapacity> capacities = capacityRepository.findAll();

        if (capacities.isEmpty()) {
            return List.of();
        }

        List<Long> agentIds = capacities.stream()
                .map(AgentCapacity::getAgentId)
                .toList();

        List<AgentWorkloadResponse> workloads = new ArrayList<>();
        for (int start = 0; start < agentIds.size(); start += 100) {
            workloads.addAll(ticketWorkloadClient.getWorkloads(
                    agentIds.subList(start, Math.min(start + 100, agentIds.size()))));
        }

        Map<Long, AgentWorkloadResponse> workloadByAgentId = workloads.stream()
                .collect(Collectors.toMap(
                        AgentWorkloadResponse::agentId,
                        Function.identity()
                ));

        return capacities.stream()
                .map(capacity -> {
                    AgentWorkloadResponse workload =
                            workloadByAgentId.get(capacity.getAgentId());

                    if (workload == null) {
                        throw new IllegalStateException(
                                "No workload data returned for agent ID: "
                                        + capacity.getAgentId()
                        );
                    }

                    long activeTickets = workload.activeTickets();
                    long freeSlots = Math.max(
                            0L,
                            capacity.getMaxActive() - activeTickets
                    );

                    return new AgentCapacityWorkloadResponse(
                            capacity.getAgentId(),
                            workload.agentName(),
                            activeTickets,
                            capacity.getMaxActive(),
                            freeSlots
                    );
                })
                .toList();
    }
}
