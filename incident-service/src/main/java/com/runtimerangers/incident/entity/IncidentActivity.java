package com.runtimerangers.incident.entity;

import com.runtimerangers.incident.enums.ActivityType;
import jakarta.persistence.*;
import lombok.Getter;
import java.time.Instant;

@Getter
@Entity
@Table(name = "incident_activities")
public class IncidentActivity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "incident_id")
    private Incident incident;

    private Long actorUserId;

    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(32)")
    private ActivityType type;

    private String message;

    @Column(columnDefinition = "datetime(6)")
    private Instant occurredAt;

    protected IncidentActivity() {}

    public IncidentActivity(Incident incident, Long actorUserId, ActivityType type, String message) {
        this.incident = incident;
        this.actorUserId = actorUserId;
        this.type = type;
        this.message = message;
        this.occurredAt = Instant.now();
    }
}
