package com.runtimerangers.ticketresolutionengine.entity;

import com.runtimerangers.ticketresolutionengine.enums.AgentSkill;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
        name = "agent_skill_mappings",
        uniqueConstraints = @UniqueConstraint(
                columnNames = {"agent_id", "skill"}
        )
)
@Getter
@Setter
@NoArgsConstructor
public class AgentSkillMapping {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "agent_id", nullable = false)
    private User agent;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private AgentSkill skill;
}
