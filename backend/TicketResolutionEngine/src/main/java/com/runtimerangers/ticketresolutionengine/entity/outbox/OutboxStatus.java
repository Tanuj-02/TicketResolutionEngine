package com.runtimerangers.ticketresolutionengine.entity.outbox;

public enum OutboxStatus {
    PENDING,
    PROCESSING,
    PUBLISHED,
    FAILED
}