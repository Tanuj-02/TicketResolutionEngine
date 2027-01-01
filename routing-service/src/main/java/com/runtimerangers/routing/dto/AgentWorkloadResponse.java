package com.runtimerangers.routing.dto;

public record AgentCapacityWorkloadResponse(
        Long agentId,
        String agentName,
        long activeTickets,
        Integer capacity,
        long freeSlots,
        boolean available
) {
}