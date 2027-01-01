
package com.runtimerangers.routing.dto;

public record AgentCapacityWorkloadResponse(
        Long agentId,
        String agentName,
        long activeTickets,
        int maxCapacity,
        long freeSlots,
        boolean available
) {
}
