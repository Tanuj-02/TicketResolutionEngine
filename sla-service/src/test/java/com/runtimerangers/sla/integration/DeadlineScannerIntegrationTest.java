
package com.runtimerangers.sla.integration;

import com.runtimerangers.sla.service.DeadlineScanner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@ActiveProfiles("test")
class DeadlineScannerIntegrationTest {

    @Autowired
    private DeadlineScanner scanner;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void cleanDatabase() {
        jdbc.update("DELETE FROM sla_alerts");
        jdbc.update("DELETE FROM ticket_deadlines");
    }

    @Test
    void scannerCreatesWarningsAndBreachesWithoutDuplicates() {
        Instant now = Instant.now();

        // Unresolved ticket in warning window
        insertTicket(101L, now.minusSeconds(60),
                now.plusSeconds(300), null);

        // Already resolved ticket must not receive a warning
        insertTicket(102L, now.minusSeconds(60),
                now.plusSeconds(300), now.minusSeconds(10));

        // Unresolved ticket past deadline
        insertTicket(103L, now.minusSeconds(120),
                now.minusSeconds(60), null);

        // Resolved late: preserve breach history
        insertTicket(104L, now.minusSeconds(120),
                now.minusSeconds(90), now.minusSeconds(30));

        // Resolved on time: no breach
        insertTicket(105L, now.minusSeconds(120),
                now.minusSeconds(60), now.minusSeconds(180));

        scanner.scan();

        assertEquals(1, countAlerts("WARNING"));
        assertEquals(2, countAlerts("BREACH"));

        // Repeated execution must not create duplicates.
        scanner.scan();

        assertEquals(1, countAlerts("WARNING"));
        assertEquals(2, countAlerts("BREACH"));

        assertEquals(0, countAlert(102L, "WARNING"));
        assertEquals(1, countAlert(103L, "BREACH"));
        assertEquals(1, countAlert(104L, "BREACH"));
        assertEquals(0, countAlert(105L, "BREACH"));
    }

    @Test
    void scannerRecoversPendingWarningsInBatchesOfOneHundred() {
        Instant now = Instant.now();

        for (long id = 1000; id < 1101; id++) {
            insertTicket(
                    id,
                    now.minusSeconds(60),
                    now.plusSeconds(600),
                    null
            );
        }

        // First worker instance processes the first batch.
        scanner.scan();
        assertEquals(100, countAlerts("WARNING"));

        // Simulate worker recreation using persisted database records.
        DeadlineScanner restartedScanner = new DeadlineScanner(jdbc);
        restartedScanner.scan();

        assertEquals(101, countAlerts("WARNING"));

        // Another execution must not create duplicate warnings.
        DeadlineScanner anotherScanner = new DeadlineScanner(jdbc);
        anotherScanner.scan();

        assertEquals(101, countAlerts("WARNING"));
    }

    @Test
    void scannerRecoversPendingBreachesInBatchesOfOneHundred() {
        Instant now = Instant.now();

        for (long id = 2000; id < 2101; id++) {
            insertTicket(
                    id,
                    now.minusSeconds(120),
                    now.minusSeconds(60),
                    null
            );
        }

        // First worker processes the first 100 breaches.
        scanner.scan();
        assertEquals(100, countAlerts("BREACH"));

        // Recreated worker recovers the remaining breach.
        DeadlineScanner restartedScanner = new DeadlineScanner(jdbc);
        restartedScanner.scan();

        assertEquals(101, countAlerts("BREACH"));

        // Repeated execution must not duplicate breaches.
        DeadlineScanner anotherScanner = new DeadlineScanner(jdbc);
        anotherScanner.scan();

        assertEquals(101, countAlerts("BREACH"));
    }

    @Test
    void concurrentScannerExecutionsDoNotCreateDuplicateAlerts()
            throws Exception {

        Instant now = Instant.now();

        // Create 50 tickets in the warning window.
        for (long id = 3000; id < 3050; id++) {
            insertTicket(
                    id,
                    now.minusSeconds(60),
                    now.plusSeconds(600),
                    null
            );
        }

        // Create 50 overdue tickets.
        for (long id = 4000; id < 4050; id++) {
            insertTicket(
                    id,
                    now.minusSeconds(120),
                    now.minusSeconds(60),
                    null
            );
        }

        int workers = 2;

        ExecutorService executor = Executors.newFixedThreadPool(workers);
        CountDownLatch ready = new CountDownLatch(workers);
        CountDownLatch start = new CountDownLatch(1);

        try {
            Future<?> first = executor.submit(() -> {
                ready.countDown();
                start.await();
                scanner.scan();
                return null;
            });

            Future<?> second = executor.submit(() -> {
                ready.countDown();
                start.await();
                scanner.scan();
                return null;
            });

            // Wait until both workers are ready.
            ready.await();

            // Start both scanner executions together.
            start.countDown();

            first.get();
            second.get();

        } finally {
            executor.shutdownNow();
        }

        // Every eligible ticket must have exactly one alert.
        assertEquals(50, countAlerts("WARNING"));
        assertEquals(50, countAlerts("BREACH"));

        // No duplicate warning or breach rows per ticket.
        assertEquals(0, countDuplicateAlerts("WARNING"));
        assertEquals(0, countDuplicateAlerts("BREACH"));
    }

    private void insertTicket(
            long ticketId,
            Instant warnAt,
            Instant dueAt,
            Instant resolvedAt
    ) {
        Instant createdAt = warnAt.minusSeconds(3600);

        jdbc.update("""
                INSERT INTO ticket_deadlines
                (ticket_id, priority, target_minutes,
                 warning_lead_minutes, created_at, warn_at,
                 due_at, resolved_at, sla_status)
                VALUES (?, 'HIGH', 120, 30, ?, ?, ?, ?, 'ON_TRACK')
                """,
                ticketId,
                Timestamp.from(createdAt),
                Timestamp.from(warnAt),
                Timestamp.from(dueAt),
                resolvedAt == null ? null : Timestamp.from(resolvedAt)
        );
    }

    private int countAlerts(String kind) {
        return jdbc.queryForObject(
                "SELECT COUNT(*) FROM sla_alerts WHERE kind = ?",
                Integer.class,
                kind
        );
    }

    private int countAlert(long ticketId, String kind) {
        return jdbc.queryForObject(
                """
                SELECT COUNT(*) FROM sla_alerts
                WHERE ticket_id = ? AND kind = ?
                """,
                Integer.class,
                ticketId,
                kind
        );
    }

    private int countDuplicateAlerts(String kind) {
        return jdbc.queryForObject(
                """
                SELECT COUNT(*)
                FROM (
                    SELECT ticket_id
                    FROM sla_alerts
                    WHERE kind = ?
                    GROUP BY ticket_id
                    HAVING COUNT(*) > 1
                ) duplicates
                """,
                Integer.class,
                kind
        );
    }
}
