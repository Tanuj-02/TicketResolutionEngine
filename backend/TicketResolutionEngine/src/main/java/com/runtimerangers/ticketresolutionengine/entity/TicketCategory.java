package com.runtimerangers.ticketresolutionengine.entity;

import com.runtimerangers.ticketresolutionengine.enums.AgentSkill;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name="ticket_categories")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class TicketCategory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, unique = true, length = 100)
    private String name;

    @Column(name = "description", length = 500)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "required_skill", length = 50)
    private AgentSkill requiredSkill;

    public TicketCategory(Long id, String name, String description) {
        this.id = id;
        this.name = name;
        this.description = description;
    }
}
