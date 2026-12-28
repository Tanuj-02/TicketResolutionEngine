package com.runtimerangers.sla.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Entity
@Getter
@Setter
@Table(name = "ticket_deadlines")
public class TicketDeadline {
    @Id
    private Long ticketId;

    private String priority;

    @Column(name = "target_minutes")
    private Integer targetMinutes;

    @Column(name = "warning_lead_minutes")
    private Integer warningLeadMinutes;

    @Column(columnDefinition = "datetime(6)")
    private Instant createdAt;

    @Column(columnDefinition = "datetime(6)")
    private Instant warnAt;

    @Column(columnDefinition = "datetime(6)")
    private Instant dueAt;

    @Column(columnDefinition = "datetime(6)")
    private Instant resolvedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "sla_status", nullable = false, length = 32)
    private SlaStatus slaStatus = SlaStatus.ON_TRACK;
}
