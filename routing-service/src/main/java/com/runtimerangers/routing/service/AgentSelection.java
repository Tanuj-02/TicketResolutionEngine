package com.runtimerangers.routing.service;

import com.runtimerangers.routing.event.RoutingDecided;
import com.runtimerangers.routing.event.TicketCreated;

// Implement this contract to enable the routing listener after selection is available.
public interface AgentSelection {
    RoutingDecided select(TicketCreated ticket);
}
