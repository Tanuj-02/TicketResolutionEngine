package com.runtimerangers.ticketresolutionengine.service;

import com.runtimerangers.ticketresolutionengine.entity.outbox.OutboxEvent;
import com.runtimerangers.ticketresolutionengine.event.TicketResolved;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OutboxPublisherTicketResolvedTest {

    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;

    @Mock
    private OutboxStateService outboxStateService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void ticketResolvedSerialization_matchesSlaConsumerUtcJsonContract() {
        UUID eventId = UUID.fromString("d3f6e718-50a0-49f5-9a75-3bc2dabc1234");
        Instant resolvedAt = Instant.parse("2026-12-28T06:20:00Z");
        TicketResolved event = new TicketResolved(eventId, 42L, resolvedAt);

        String json = objectMapper.writeValueAsString(event);
        JsonNode node = objectMapper.readTree(json);

        assertEquals(3, node.size());
        assertEquals("d3f6e718-50a0-49f5-9a75-3bc2dabc1234", node.get("eventId").asString());
        assertEquals(42L, node.get("ticketId").asLong());
        assertEquals("2026-12-28T06:20:00Z", node.get("resolvedAt").asString());
        assertTrue(node.get("resolvedAt").asString().endsWith("Z"));
        assertFalse(node.has("status"));
    }

    @Test
    void outboxPublisher_publishesTicketResolvedToKafkaAndMarksPublishedOnAck() {
        UUID eventId = UUID.fromString("d3f6e718-50a0-49f5-9a75-3bc2dabc1234");
        String payload = objectMapper.writeValueAsString(
                new TicketResolved(eventId, 42L, Instant.parse("2026-12-28T06:20:00Z"))
        );

        OutboxEvent outboxEvent = new OutboxEvent(eventId, "ticket.resolved", "42", payload);
        outboxEvent.setId(99L);

        OutboxPublisher publisher = new OutboxPublisher(kafkaTemplate, outboxStateService);
        ReflectionTestUtils.setField(publisher, "batchSize", 50);

        when(outboxStateService.claimBatch(50)).thenReturn(List.of(outboxEvent));
        CompletableFuture<SendResult<String, String>> ackFuture = CompletableFuture.completedFuture(null);
        when(kafkaTemplate.send("ticket.resolved", "42", payload)).thenReturn(ackFuture);

        publisher.publishPendingEvents();

        verify(kafkaTemplate).send("ticket.resolved", "42", payload);
        verify(outboxStateService).markPublished(99L);
        verify(outboxStateService, never()).scheduleRetry(eq(99L), anyString());
    }

    @Test
    void outboxPublisher_schedulesRetryWhenKafkaAckFails() {
        UUID eventId = UUID.fromString("d3f6e718-50a0-49f5-9a75-3bc2dabc1234");
        String payload = objectMapper.writeValueAsString(
                new TicketResolved(eventId, 42L, Instant.parse("2026-12-28T06:20:00Z"))
        );

        OutboxEvent outboxEvent = new OutboxEvent(eventId, "ticket.resolved", "42", payload);
        outboxEvent.setId(100L);

        OutboxPublisher publisher = new OutboxPublisher(kafkaTemplate, outboxStateService);
        ReflectionTestUtils.setField(publisher, "batchSize", 50);

        when(outboxStateService.claimBatch(50)).thenReturn(List.of(outboxEvent));
        CompletableFuture<SendResult<String, String>> failedFuture = new CompletableFuture<>();
        failedFuture.completeExceptionally(new RuntimeException("Kafka broker unavailable"));
        when(kafkaTemplate.send("ticket.resolved", "42", payload)).thenReturn(failedFuture);

        publisher.publishPendingEvents();

        verify(outboxStateService, never()).markPublished(100L);
        verify(outboxStateService).scheduleRetry(eq(100L), anyString());
    }
}
