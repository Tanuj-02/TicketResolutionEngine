package com.runtimerangers.sla.entity;

/**
 * Lifecycle status of a ticket's SLA tracking record.
 */
public enum SlaStatus {
    PENDING_CREATION,
    ON_TRACK,
    RESOLVED_ON_TIME,
    RESOLVED_LATE
}
