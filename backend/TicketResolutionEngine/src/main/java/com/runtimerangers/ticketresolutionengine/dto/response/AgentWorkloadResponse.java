package com.runtimerangers.ticketresolutionengine.dto.response;

public record AgentWorkloadResponse(
        Long agentId,
        String agentName,
        long activeTickets,
        int maxCapacity,
        long freeSlots,
        boolean available
) {
}