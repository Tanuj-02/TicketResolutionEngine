package com.runtimerangers.incident.entity;

import com.runtimerangers.incident.enums.IncidentSeverity;
import com.runtimerangers.incident.enums.IncidentStatus;
import jakarta.persistence.*;
import lombok.Getter;
import java.time.Instant;

@Getter
@Entity
@Table(name = "incidents")
public class Incident {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String code;

    private String title;

    @Column(columnDefinition = "text")
    private String description;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "application_service_id")
    private ApplicationService applicationService;

    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(16)")
    private IncidentSeverity severity;

    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(24)")
    private IncidentStatus status;

    private Long createdByUserId;

    private Long assignedResponderId;

    @Column(columnDefinition = "text")
    private String resolution;

    @Column(columnDefinition = "datetime(6)")
    private Instant createdAt;

    @Column(columnDefinition = "datetime(6)")
    private Instant acknowledgedAt;

    @Column(columnDefinition = "datetime(6)")
    private Instant resolvedAt;

    @Column(columnDefinition = "datetime(6)")
    private Instant closedAt;

    @Version
    private Long version;

    protected Incident() {}

    public Incident(String code, String title, String description, ApplicationService service,
                    IncidentSeverity severity, Long creatorId) {
        this.code = code;
        this.title = title;
        this.description = description;
        this.applicationService = service;
        this.severity = severity;
        this.createdByUserId = creatorId;
        this.createdAt = Instant.now();
        this.status = IncidentStatus.OPEN;
    }

    public void assign(Long responderId) {
        requireActive();
        this.assignedResponderId = java.util.Objects.requireNonNull(responderId);
    }

    public void changeSeverity(IncidentSeverity severity) {
        requireActive();
        this.severity = java.util.Objects.requireNonNull(severity);
    }

    private void requireActive() {
        if (status == IncidentStatus.RESOLVED || status == IncidentStatus.CLOSED) {
            throw new IllegalStateException("The incident is already resolved.");
        }
    }

    private void requireStatus(IncidentStatus expected) {
        if (status != expected) {
            throw new IllegalStateException("Expected " + expected + " but incident is " + status);
        }
    }

    public void acknowledge() {
        requireStatus(IncidentStatus.OPEN);
        if (assignedResponderId == null) {
            throw new IllegalStateException("Assign a responder before acknowledgment.");
        }
        status = IncidentStatus.ACKNOWLEDGED;
        acknowledgedAt = Instant.now();
    }

    public void investigate() {
        requireStatus(IncidentStatus.ACKNOWLEDGED);
        status = IncidentStatus.INVESTIGATING;
    }

    public void resolve(String resolution) {
        requireStatus(IncidentStatus.INVESTIGATING);
        if (resolution == null || resolution.isBlank()) {
            throw new IllegalArgumentException("A resolution is required.");
        }
        this.resolution = resolution.trim();
        status = IncidentStatus.RESOLVED;
        resolvedAt = Instant.now();
    }

    public void close() {
        requireStatus(IncidentStatus.RESOLVED);
        status = IncidentStatus.CLOSED;
        closedAt = Instant.now();
    }
}
