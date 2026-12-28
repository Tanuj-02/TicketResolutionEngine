package com.runtimerangers.sla.integration;

import com.runtimerangers.sla.entity.SlaStatus;
import com.runtimerangers.sla.entity.TicketDeadline;
import com.runtimerangers.sla.event.TicketCreatedEvent;
import com.runtimerangers.sla.event.TicketResolvedEvent;
import com.runtimerangers.sla.repository.ProcessedSlaEventRepository;
import com.runtimerangers.sla.repository.TicketDeadlineRepository;
import com.runtimerangers.sla.service.SlaLifecycleService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

@SpringBootTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:sla_lifecycle_test;MODE=MySQL;DB_CLOSE_DELAY=-1"
})
@ActiveProfiles("test")
class SlaLifecycleIntegrationTest {

    @Autowired
    private SlaLifecycleService slaLifecycleService;

    @Autowired
    private TicketDeadlineRepository ticketDeadlineRepository;

    @Autowired
    private ProcessedSlaEventRepository processedSlaEventRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUpDatabase() {
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS sla_alerts (
                    id BIGINT PRIMARY KEY AUTO_INCREMENT,
                    ticket_id BIGINT NOT NULL,
                    kind VARCHAR(12) NOT NULL,
                    triggered_at DATETIME(6) NOT NULL
                )
                """);
        jdbcTemplate.update("DELETE FROM sla_alerts");
        processedSlaEventRepository.deleteAll();
        ticketDeadlineRepository.deleteAll();

        jdbcTemplate.update("DELETE FROM sla_policies");
        jdbcTemplate.update("""
                INSERT INTO sla_policies(priority, target_minutes, warning_lead_minutes)
                VALUES ('LOW', 1440, 120), ('MEDIUM', 480, 60), ('HIGH', 120, 30), ('CRITICAL', 30, 10)
                """);
    }

    @Test
    void outOfOrderResolutionBeforeCreation_computesOnTimeWhenCreationArrivesAndNeverResetsToOnTrack() {
        long ticketId = 101L;
        Instant resolvedAt = Instant.parse("2026-12-27T05:15:00Z");
        Instant createdAt = Instant.parse("2026-12-27T04:30:00Z"); // HIGH dueAt = 06:30:00Z

        slaLifecycleService.processTicketResolved(
                new TicketResolvedEvent(UUID.randomUUID(), ticketId, resolvedAt)
        );

        TicketDeadline pending = ticketDeadlineRepository.findById(ticketId).orElseThrow();
        assertEquals(SlaStatus.PENDING_CREATION, pending.getSlaStatus());
        assertEquals(resolvedAt, pending.getResolvedAt());
        assertNull(pending.getDueAt());

        slaLifecycleService.processTicketCreated(
                new TicketCreatedEvent(UUID.randomUUID(), ticketId, 5L, "HIGH", createdAt)
        );

        TicketDeadline completed = ticketDeadlineRepository.findById(ticketId).orElseThrow();
        assertEquals(SlaStatus.RESOLVED_ON_TIME, completed.getSlaStatus());
        assertEquals(resolvedAt, completed.getResolvedAt());
        assertEquals(createdAt, completed.getCreatedAt());
        assertEquals(Instant.parse("2026-12-27T06:30:00Z"), completed.getDueAt());
        assertEquals(Instant.parse("2026-12-27T06:00:00Z"), completed.getWarnAt());
    }

    @Test
    void outOfOrderResolutionBeforeCreation_computesLateWhenResolvedAfterDueAt() {
        long ticketId = 102L;
        Instant createdAt = Instant.parse("2026-12-27T04:30:00Z"); // CRITICAL dueAt = 05:00:00Z
        Instant resolvedAt = Instant.parse("2026-12-27T05:05:00Z");

        slaLifecycleService.processTicketResolved(
                new TicketResolvedEvent(UUID.randomUUID(), ticketId, resolvedAt)
        );

        slaLifecycleService.processTicketCreated(
                new TicketCreatedEvent(UUID.randomUUID(), ticketId, 5L, "CRITICAL", createdAt)
        );

        TicketDeadline completed = ticketDeadlineRepository.findById(ticketId).orElseThrow();
        assertEquals(SlaStatus.RESOLVED_LATE, completed.getSlaStatus());
        assertEquals(resolvedAt, completed.getResolvedAt());
    }

    @Test
    void concurrentDuplicateCreationAndResolutionEvents_createSingleRecordAndPreserveIdempotency() throws Exception {
        long ticketId = 200L;
        Instant createdAt = Instant.parse("2026-12-27T04:30:00Z");
        Instant resolvedAt = Instant.parse("2026-12-27T05:00:00Z");
        UUID sharedCreatedEventId = UUID.randomUUID();

        int threads = 8;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);

        List<Callable<Void>> tasks = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            final UUID eventId = (i % 2 == 0) ? sharedCreatedEventId : UUID.randomUUID();
            tasks.add(() -> {
                ready.countDown();
                start.await();
                slaLifecycleService.processTicketCreated(
                        new TicketCreatedEvent(eventId, ticketId, 5L, "HIGH", createdAt)
                );
                return null;
            });
        }

        List<Future<Void>> futures = new ArrayList<>();
        for (Callable<Void> task : tasks) {
            futures.add(executor.submit(task));
        }
        ready.await();
        start.countDown();
        for (Future<Void> future : futures) {
            future.get();
        }

        // Now fire concurrent duplicate resolution events
        CountDownLatch resReady = new CountDownLatch(threads);
        CountDownLatch resStart = new CountDownLatch(1);
        UUID sharedResolvedEventId = UUID.randomUUID();
        List<Future<Void>> resFutures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            final UUID eventId = (i % 2 == 0) ? sharedResolvedEventId : UUID.randomUUID();
            resFutures.add(executor.submit(() -> {
                resReady.countDown();
                resStart.await();
                slaLifecycleService.processTicketResolved(
                        new TicketResolvedEvent(eventId, ticketId, resolvedAt)
                );
                return null;
            }));
        }
        resReady.await();
        resStart.countDown();
        for (Future<Void> future : resFutures) {
            future.get();
        }
        executor.shutdown();

        assertEquals(1L, ticketDeadlineRepository.count());
        TicketDeadline saved = ticketDeadlineRepository.findById(ticketId).orElseThrow();
        assertNotNull(saved.getDueAt());
        assertEquals(resolvedAt, saved.getResolvedAt());
        assertEquals(SlaStatus.RESOLVED_ON_TIME, saved.getSlaStatus());
    }
}
