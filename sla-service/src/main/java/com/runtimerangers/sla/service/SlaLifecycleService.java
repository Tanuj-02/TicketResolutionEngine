package com.runtimerangers.sla.service;

import com.runtimerangers.sla.event.TicketCreatedEvent;
import com.runtimerangers.sla.repository.SlaPolicyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Locale;

/**
 * Orchestrates SLA lifecycle state transitions from Ticket Service Kafka events.
 */
@Service
@RequiredArgsConstructor
public class SlaLifecycleService {

    private final JdbcTemplate db;
    private final SlaPolicyRepository policies;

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

        String normalizedPriority = event.priority().trim().toUpperCase(Locale.ROOT);
        var policy = policies.findById(normalizedPriority)
                .orElseThrow(() -> new IllegalArgumentException(
                        "No SLA policy found for priority: " + event.priority()
                ));

        LocalDateTime created = LocalDateTime.ofInstant(event.createdAt(), ZoneOffset.UTC);
        LocalDateTime due = created.plusMinutes(policy.getTargetMinutes());
        LocalDateTime warn = due.minusMinutes(policy.getWarningLeadMinutes());

        db.update("""
                INSERT INTO ticket_deadlines(ticket_id) VALUES (?)
                ON DUPLICATE KEY UPDATE ticket_id=ticket_id
                """, event.ticketId());

        db.update("""
                UPDATE ticket_deadlines
                SET priority=?, target_minutes=?, warning_lead_minutes=?,
                    created_at=?, warn_at=?, due_at=?
                WHERE ticket_id=? AND created_at IS NULL
                """,
                normalizedPriority,
                policy.getTargetMinutes(),
                policy.getWarningLeadMinutes(),
                created,
                warn,
                due,
                event.ticketId());
    }

    @Transactional
    public void processProvisionalResolved(long ticketId, Instant resolvedAt) {
        LocalDateTime resolved = LocalDateTime.ofInstant(resolvedAt, ZoneOffset.UTC);
        db.update("""
                INSERT INTO ticket_deadlines(ticket_id,resolved_at) VALUES (?,?)
                ON DUPLICATE KEY UPDATE resolved_at=COALESCE(LEAST(resolved_at,?),?)
                """, ticketId, resolved, resolved, resolved);
        db.update("""
                DELETE a FROM sla_alerts a JOIN ticket_deadlines d ON d.ticket_id=a.ticket_id
                WHERE a.ticket_id=? AND ((a.kind='BREACH' AND d.resolved_at<=d.due_at)
                OR (a.kind='WARNING' AND d.resolved_at<=d.warn_at))
                """, ticketId);
    }
}
