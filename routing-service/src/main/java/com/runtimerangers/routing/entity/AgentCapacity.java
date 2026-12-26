package com.runtimerangers.routing.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "agent_capacities")
@Getter
@Setter
public class AgentCapacity {
    @Id
    private Long agentId;

    private Integer maxActive;
}
