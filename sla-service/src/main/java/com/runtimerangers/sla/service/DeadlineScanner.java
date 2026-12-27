package com.runtimerangers.sla.service;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class DeadlineScanner {
    private final JdbcTemplate db;

    @Scheduled(fixedDelayString = "${sla.scan-ms:10000}")
    @Transactional
    public void scan() {
        db.update("""
                INSERT INTO sla_alerts(ticket_id,kind,triggered_at)
                SELECT ticket_id,'WARNING',warn_at FROM ticket_deadlines
                WHERE resolved_at IS NULL AND warn_at<=UTC_TIMESTAMP(6) AND due_at>=UTC_TIMESTAMP(6)
                AND NOT EXISTS (SELECT 1 FROM sla_alerts a WHERE a.ticket_id=ticket_deadlines.ticket_id AND a.kind='WARNING')
                ORDER BY warn_at LIMIT 100 ON DUPLICATE KEY UPDATE id=sla_alerts.id
                """);
        db.update("""
                INSERT INTO sla_alerts(ticket_id,kind,triggered_at)
                SELECT ticket_id,'BREACH',due_at FROM ticket_deadlines
                WHERE due_at<UTC_TIMESTAMP(6) AND (resolved_at IS NULL OR resolved_at>due_at)
                AND NOT EXISTS (SELECT 1 FROM sla_alerts a WHERE a.ticket_id=ticket_deadlines.ticket_id AND a.kind='BREACH')
                ORDER BY due_at LIMIT 100 ON DUPLICATE KEY UPDATE id=sla_alerts.id
                """);
    }
}
