package com.runtimerangers.sla.service;

import com.runtimerangers.sla.repository.SlaPolicyRepository;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
public class DeadlineConsumer {
    public record Created(UUID eventId, long ticketId, long categoryId, String priority, Instant createdAt) {}
    public record Resolved(UUID eventId, long ticketId, Instant resolvedAt) {}

    private final ObjectMapper json;
    private final JdbcTemplate db;
    private final SlaPolicyRepository policies;

    @Transactional
    @KafkaListener(topics = "ticket.created")
    public void created(String payload) {
        Created event = json.readValue(payload, Created.class);
        validate(event.eventId(), event.ticketId(), event.createdAt());
        if (event.priority() == null || event.priority().isBlank()) {
            throw new IllegalArgumentException("Ticket priority is required");
        }

        var policy = policies.findById(event.priority().toUpperCase(java.util.Locale.ROOT))
                .orElseThrow(() -> new IllegalArgumentException(
                        "No SLA policy found for priority: " + event.priority()
                ));
        var created = LocalDateTime.ofInstant(event.createdAt(), ZoneOffset.UTC);
        var due = created.plusMinutes(policy.getTargetMinutes());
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
                event.priority(),
                policy.getTargetMinutes(),
                policy.getWarningLeadMinutes(),
                created,
                due.minusMinutes(policy.getWarningLeadMinutes()),
                due,
                event.ticketId());
    }

    @Transactional
    @KafkaListener(topics = "ticket.resolved")
    public void resolved(String payload) {
        Resolved event = json.readValue(payload, Resolved.class);
        validate(event.eventId(), event.ticketId(), event.resolvedAt());
        var resolved = LocalDateTime.ofInstant(event.resolvedAt(), ZoneOffset.UTC);
        db.update("""
                INSERT INTO ticket_deadlines(ticket_id,resolved_at) VALUES (?,?)
                ON DUPLICATE KEY UPDATE resolved_at=COALESCE(LEAST(resolved_at,?),?)
                """, event.ticketId(), resolved, resolved, resolved);
        // Correct provisional alerts when a resolution arrives late from Kafka.
        db.update("""
                DELETE a FROM sla_alerts a JOIN ticket_deadlines d ON d.ticket_id=a.ticket_id
                WHERE a.ticket_id=? AND ((a.kind='BREACH' AND d.resolved_at<=d.due_at)
                OR (a.kind='WARNING' AND d.resolved_at<=d.warn_at))
                """, event.ticketId());
    }

    private void validate(UUID id, long ticketId, Instant time) {
        if (id == null || ticketId <= 0 || time == null) throw new IllegalArgumentException("Invalid SLA event");
    }
}
