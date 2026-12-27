package com.runtimerangers.ticketresolutionengine.service;

import com.runtimerangers.ticketresolutionengine.entity.outbox.OutboxEvent;
import com.runtimerangers.ticketresolutionengine.entity.outbox.OutboxStatus;
import com.runtimerangers.ticketresolutionengine.repository.OutboxEventRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class OutboxStateService {

    private final OutboxEventRepository repository;

    @Value("${app.outbox.max-attempts:10}")
    private int maxAttempts;

    public OutboxStateService(
            OutboxEventRepository repository
    ) {
        this.repository = repository;
    }

    // 1. Get pending events and mark them PROCESSING
    @Transactional
    public List<OutboxEvent> claimBatch(int batchSize) {

        if (batchSize <= 0) {
            throw new IllegalArgumentException(
                    "Batch size must be positive"
            );
        }

        Instant now = Instant.now();

        List<OutboxEvent> events =
                repository.findClaimable(
                        OutboxStatus.PENDING,
                        OutboxStatus.PROCESSING,
                        now,
                        PageRequest.of(0, batchSize)
                );

        for (OutboxEvent event : events) {
            event.setStatus(OutboxStatus.PROCESSING);

            // Lease: allow recovery if a publisher crashes.
            event.setLockedUntil(now.plusSeconds(300));
        }

        return events;
    }

    // 2. Mark event as successfully published
    @Transactional
    public void markPublished(Long eventId) {

        OutboxEvent event = repository.findById(eventId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Outbox event not found: " + eventId
                        )
                );

        event.setStatus(OutboxStatus.PUBLISHED);
        event.setPublishedAt(Instant.now());
        event.setLockedUntil(null);
        event.setLastError(null);
    }

    // 3. Schedule retry after Kafka failure
    @Transactional
    public void scheduleRetry(
            Long eventId,
            String errorMessage
    ) {

        OutboxEvent event = repository.findById(eventId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Outbox event not found: " + eventId
                        )
                );

        int attempts = event.getAttempts() + 1;

        event.setAttempts(attempts);
        event.setLastError(limitError(errorMessage));
        event.setLockedUntil(null);

        if (attempts >= maxAttempts) {

            event.setStatus(OutboxStatus.FAILED);

        } else {

            // Exponential backoff: 2, 4, 8, 16... seconds
            long delaySeconds =
                    Math.min(300, 1L << Math.min(attempts, 8));

            event.setStatus(OutboxStatus.PENDING);
            event.setNextAttemptAt(
                    Instant.now().plusSeconds(delaySeconds)
            );
        }
    }

    private String limitError(String error) {

        if (error == null) {
            return "Unknown Kafka publishing error";
        }

        return error.length() > 1000
                ? error.substring(0, 1000)
                : error;
    }
}