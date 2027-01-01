package com.runtimerangers.routing.dto;

public record AgentWorkloadResponse(
        Long agentId,
        String agentName,
        long activeTickets,
        int maxCapacity,
        long freeSlots,
        boolean available
) {
}