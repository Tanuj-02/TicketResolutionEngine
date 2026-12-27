package com.runtimerangers.sla.entity;

import jakarta.persistence.*;
import lombok.Getter;
import java.time.Instant;

@Entity
@Getter
@Table(name = "ticket_deadlines")
public class TicketDeadline {
    @Id
    private Long ticketId;

    private String priority;

    @Column(columnDefinition = "datetime(6)")
    private Instant createdAt;

    @Column(columnDefinition = "datetime(6)")
    private Instant warnAt;

    @Column(columnDefinition = "datetime(6)")
    private Instant dueAt;

    @Column(columnDefinition = "datetime(6)")
    private Instant resolvedAt;
}
