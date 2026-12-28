package com.runtimerangers.ticketresolutionengine.event;

public enum RoutingOutcome {
    SELECTED,
    CATEGORY_UNMAPPED,
    NO_SKILL_MATCH,
    OFF_SHIFT,
    AT_CAPACITY
}