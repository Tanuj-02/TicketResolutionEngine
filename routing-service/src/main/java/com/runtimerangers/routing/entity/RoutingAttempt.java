package com.runtimerangers.routing.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.Instant;

@Entity
@Table(name = "routing_attempts")
@Getter
@Setter
public class RoutingAttempt {
    @Id
    private String eventId;

    private Long ticketId;

    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(32)")
    private RoutingOutcome outcome;

    private Long selectedAgentId;

    @Column(name = "selected_capacity")
    private Integer selectedCapacity;

    @Column(columnDefinition = "datetime(6)")
    private Instant decidedAt;
}
