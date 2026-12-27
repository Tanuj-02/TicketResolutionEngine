package com.runtimerangers.sla.entity;

import jakarta.persistence.*;
import lombok.Getter;
import java.time.Instant;

@Entity
@Getter
@Table(name = "sla_alerts")
public class SlaAlert {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long ticketId;

    private String kind;

    @Column(columnDefinition = "datetime(6)")
    private Instant triggeredAt;
}
