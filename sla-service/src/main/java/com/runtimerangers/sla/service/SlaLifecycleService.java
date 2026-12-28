package com.runtimerangers.sla.service;

import com.runtimerangers.sla.entity.SlaStatus;
import com.runtimerangers.sla.entity.TicketDeadline;
import com.runtimerangers.sla.event.TicketCreatedEvent;
import com.runtimerangers.sla.event.TicketResolvedEvent;
import com.runtimerangers.sla.repository.ProcessedSlaEventRepository;
import com.runtimerangers.sla.repository.SlaPolicyRepository;
import com.runtimerangers.sla.repository.TicketDeadlineRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

/**
 * Orchestrates SLA lifecycle state transitions from Ticket Service Kafka events.
 */
@Service
@RequiredArgsConstructor
public class SlaLifecycleService {

    private final JdbcTemplate db;
    private final SlaPolicyRepository policies;
    private final TicketDeadlineRepository ticketDeadlines;
    private final ProcessedSlaEventRepository processedEvents;
    private final Clock clock;

    @Transactional
    public void processTicketCreated(TicketCreatedEvent event) {
        if (event == null
                || event.eventId() == null
                || event.ticketId() <= 0
                || event.categoryId() <= 0
                || event.createdAt() == null
                || event.priority() == null
                || event.priority().isBlank()) {
            throw new IllegalArgumentException("Invalid ticket.created event payload");
        }

        String eventId = event.eventId().toString();
        if (processedEvents.existsById(eventId)) {
            return;
        }

        if (!claimEvent(eventId, "TICKET_CREATED", event.ticketId())) {
            return;
        }

        String normalizedPriority = event.priority().trim().toUpperCase(Locale.ROOT);
        var policy = policies.findById(normalizedPriority)
                .orElseThrow(() -> new IllegalArgumentException(
                        "No SLA policy found for priority: " + event.priority()
                ));

        db.update("""
                INSERT INTO ticket_deadlines(ticket_id, sla_status) VALUES (?, ?)
                ON DUPLICATE KEY UPDATE ticket_id = ticket_id
                """, event.ticketId(), SlaStatus.ON_TRACK.name());

        TicketDeadline deadline = ticketDeadlines.findByIdForUpdate(event.ticketId())
                .orElseThrow(() -> new IllegalStateException(
                        "SLA record missing after upsert for ticketId=" + event.ticketId()
                ));

        // Preserve original applied policy and deadlines if a duplicate creation event arrives
        if (deadline.getCreatedAt() == null) {
            Instant createdAt = event.createdAt();
            Instant dueAt = createdAt.plus(policy.getTargetMinutes(), ChronoUnit.MINUTES);
            Instant warnAt = dueAt.minus(policy.getWarningLeadMinutes(), ChronoUnit.MINUTES);

            deadline.setPriority(normalizedPriority);
            deadline.setTargetMinutes(policy.getTargetMinutes());
            deadline.setWarningLeadMinutes(policy.getWarningLeadMinutes());
            deadline.setCreatedAt(createdAt);
            deadline.setWarnAt(warnAt);
            deadline.setDueAt(dueAt);

            // Never reset an already-resolved ticket back to ON_TRACK
            if (deadline.getResolvedAt() != null) {
                deadline.setSlaStatus(resolveStatus(deadline.getResolvedAt(), dueAt));
                ticketDeadlines.save(deadline);
                cleanupProvisionalAlerts(event.ticketId());
            } else {
                deadline.setSlaStatus(SlaStatus.ON_TRACK);
                ticketDeadlines.save(deadline);
            }
        }
    }

    @Transactional
    public void processTicketResolved(TicketResolvedEvent event) {
        if (event == null
                || event.eventId() == null
                || event.ticketId() <= 0
                || event.resolvedAt() == null) {
            throw new IllegalArgumentException("Invalid ticket.resolved event payload");
        }

        String eventId = event.eventId().toString();
        if (processedEvents.existsById(eventId)) {
            return;
        }

        if (!claimEvent(eventId, "TICKET_RESOLVED", event.ticketId())) {
            return;
        }

        db.update("""
                INSERT INTO ticket_deadlines(ticket_id, sla_status) VALUES (?, ?)
                ON DUPLICATE KEY UPDATE ticket_id = ticket_id
                """, event.ticketId(), SlaStatus.PENDING_CREATION.name());

        TicketDeadline deadline = ticketDeadlines.findByIdForUpdate(event.ticketId())
                .orElseThrow(() -> new IllegalStateException(
                        "SLA record missing after upsert for ticketId=" + event.ticketId()
                ));

        // Preserve original resolution timestamp if already resolved
        if (deadline.getResolvedAt() == null) {
            deadline.setResolvedAt(event.resolvedAt());

            if (deadline.getDueAt() != null) {
                deadline.setSlaStatus(resolveStatus(event.resolvedAt(), deadline.getDueAt()));
                ticketDeadlines.save(deadline);
                cleanupProvisionalAlerts(event.ticketId());
            } else {
                deadline.setSlaStatus(SlaStatus.PENDING_CREATION);
                ticketDeadlines.save(deadline);
            }
        }
    }

    private SlaStatus resolveStatus(Instant resolvedAt, Instant dueAt) {
        if (!resolvedAt.isAfter(dueAt)) {
            return SlaStatus.RESOLVED_ON_TIME;
        }
        return SlaStatus.RESOLVED_LATE;
    }

    private void cleanupProvisionalAlerts(long ticketId) {
        db.update("""
                DELETE FROM sla_alerts
                WHERE ticket_id = ?
                  AND EXISTS (
                      SELECT 1
                      FROM ticket_deadlines d
                      WHERE d.ticket_id = sla_alerts.ticket_id
                        AND ((sla_alerts.kind = 'BREACH' AND d.resolved_at <= d.due_at)
                          OR (sla_alerts.kind = 'WARNING' AND d.resolved_at <= d.warn_at))
                  )
                """, ticketId);
    }

    protected boolean claimEvent(String eventId, String eventType, long ticketId) {
        LocalDateTime now = LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
        int inserted = db.update("""
                INSERT IGNORE INTO sla_processed_events(event_id, event_type, ticket_id, processed_at)
                VALUES (?, ?, ?, ?)
                """, eventId, eventType, ticketId, now);
        return inserted > 0;
    }
}
