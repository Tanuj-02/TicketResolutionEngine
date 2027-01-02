package com.runtimerangers.routing.service;

import com.runtimerangers.routing.client.TicketWorkloadClient;
import com.runtimerangers.routing.dto.AgentCapacityWorkloadResponse;
import com.runtimerangers.routing.dto.AgentWorkloadResponse;
import com.runtimerangers.routing.entity.AgentCapacity;
import com.runtimerangers.routing.repository.AgentCapacityRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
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
            List<Long> batch = agentIds.subList(
                    start,
                    Math.min(start + 100, agentIds.size())
            );

            workloads.addAll(ticketWorkloadClient.getWorkloads(batch));
        }

        Map<Long, AgentWorkloadResponse> workloadByAgentId = workloads.stream()
                .collect(Collectors.toMap(
                        AgentWorkloadResponse::agentId,
                        Function.identity()
                ));

        return capacities.stream()
                // Backend returns workload only for enabled agents.
                .filter(capacity ->
                        workloadByAgentId.containsKey(capacity.getAgentId()))
                .map(capacity -> {
                    AgentWorkloadResponse workload =
                            workloadByAgentId.get(capacity.getAgentId());

                    if (workload.maxCapacity() != capacity.getMaxActive()) {
                        throw new IllegalStateException(
                                "Capacity mismatch for agent "
                                        + capacity.getAgentId()
                        );
                    }

                    long freeSlots = Math.max(
                            0L,
                            workload.maxCapacity() - workload.activeTickets()
                    );

                    return new AgentCapacityWorkloadResponse(
                            workload.agentId(),
                            workload.agentName(),
                            workload.activeTickets(),
                            workload.maxCapacity(),
                            freeSlots,
                            freeSlots > 0
                    );
                })
                .toList();
    }
}