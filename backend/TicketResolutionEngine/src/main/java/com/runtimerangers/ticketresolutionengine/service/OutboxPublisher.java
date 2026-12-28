package com.runtimerangers.ticketresolutionengine.service;

import com.runtimerangers.ticketresolutionengine.entity.outbox.OutboxEvent;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.TimeUnit;

@Component
public class OutboxPublisher {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final OutboxStateService outboxStateService;

    @Value("${app.outbox.batch-size:50}")
    private int batchSize;

    public OutboxPublisher(
            KafkaTemplate<String, String> kafkaTemplate,
            OutboxStateService outboxStateService
    ) {
        this.kafkaTemplate = kafkaTemplate;
        this.outboxStateService = outboxStateService;
    }

    @Scheduled(fixedDelayString =
            "${app.outbox.poll-delay-ms:1000}")
    public void publishPendingEvents() {

        List<OutboxEvent> events =
                outboxStateService.claimBatch(batchSize);

        for (OutboxEvent event : events) {
            try {
                kafkaTemplate.send(
                        event.getTopic(),
                        event.getMessageKey(),
                        event.getPayload()
                ).get(10, TimeUnit.SECONDS);

                outboxStateService.markPublished(event.getId());

            } catch (Exception exception) {

                outboxStateService.scheduleRetry(
                        event.getId(),
                        exception.getMessage()
                );
            }
        }
    }
}