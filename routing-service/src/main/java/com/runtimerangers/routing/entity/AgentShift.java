package com.runtimerangers.routing.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.Instant;

@Entity
@Table(name = "agent_shifts")
@Getter
@Setter
public class AgentShift {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long agentId;

    @Column(columnDefinition = "datetime(6)")
    private Instant startsAt;

    @Column(columnDefinition = "datetime(6)")
    private Instant endsAt;
}
