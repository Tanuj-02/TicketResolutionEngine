package com.runtimerangers.routing.dto;

public record AgentCapacityContract(
        Long agentId,
        String agentName,
        long activeTickets,
        int maxActive,
        long freeSlots,
        boolean available
) {
}