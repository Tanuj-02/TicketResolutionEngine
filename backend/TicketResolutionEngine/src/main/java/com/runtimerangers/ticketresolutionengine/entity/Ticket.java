package com.runtimerangers.ticketresolutionengine.entity;

import com.runtimerangers.ticketresolutionengine.enums.Priority;
import com.runtimerangers.ticketresolutionengine.enums.TicketStatus;
import com.runtimerangers.ticketresolutionengine.entity.User;
import jakarta.persistence.*;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.AccessLevel;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "tickets",
        indexes = {
                @Index(
                        name = "idx_tickets_status_priority",
                        columnList = "status, priority"
                ),
                @Index(
                        name = "idx_tickets_category",
                        columnList = "category_id"
                ),
                @Index(
                        name = "idx_tickets_created_by",
                        columnList = "created_by"
                ),
                @Index(
                        name = "idx_tickets_assigned_agent",
                        columnList = "assigned_agent_id"
                )
        }
)
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Ticket {

    // Primary Key
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    // Unique Ticket Number
    @Column(
            name = "ticket_code",
            nullable = false,
            unique = true,
            updatable = false,
            length = 50
    )
    private String ticketCode;


    // Ticket Title
    @Column(
            name = "title",
            nullable = false,
            length = 150
    )
    private String title;


    // Complete Issue Description
    @Column(
            name = "description",
            nullable = false,
            columnDefinition = "TEXT"
    )
    private String description;


    // Ticket Category Relationship
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "category_id",
            nullable = false
    )
    private TicketCategory category;


    // Ticket Priority
    @Enumerated(EnumType.STRING)
    @Column(
            name = "priority",
            nullable = false,
            length = 20
    )
    private Priority priority;


    // Ticket Status
    @Enumerated(EnumType.STRING)
    @Column(
            name = "status",
            nullable = false,
            length = 20
    )
    private TicketStatus status = TicketStatus.OPEN;

    @Column(name = "resolution", columnDefinition = "TEXT")
    private String resolution;


    // Employee Who Created Ticket
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "created_by",
            nullable = false,
            updatable = false
    )
    private User createdBy;


    // Currently Assigned Support Agent
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "assigned_agent_id"
    )
    private User assignedAgent;


    // Creation Timestamp
    @Column(
            name = "created_at",
            nullable = false,
            updatable = false
    )
    private LocalDateTime createdAt;


    // Last Updated Timestamp
    @Column(
            name = "updated_at",
            nullable = false
    )
    private LocalDateTime updatedAt;


    // Runs Before New Record Is Saved
    @PrePersist
    protected void onCreate() {

        LocalDateTime now = LocalDateTime.now();

        if (status == null) {
            status = TicketStatus.OPEN;
        }

        createdAt = now;
        updatedAt = now;
    }


    // Runs Before Existing Record Is Updated
    @PreUpdate
    protected void onUpdate() {

        updatedAt = LocalDateTime.now();

    }
    public Ticket(
            String title,
            String description,
            TicketCategory category,
            Priority priority,
            User createdBy
    ) {
        this.title = title;
        this.description = description;
        this.category = category;
        this.priority = priority;
        this.createdBy = createdBy;
    }
}