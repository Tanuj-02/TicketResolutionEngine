package com.runtimerangers.ticketresolutionengine.kafka;

import com.runtimerangers.ticketresolutionengine.event.RoutingDecided;
import com.runtimerangers.ticketresolutionengine.event.RoutingOutcome;
import com.runtimerangers.ticketresolutionengine.service.RoutingDecisionService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.eq;

@ExtendWith(MockitoExtension.class)
class RoutingDecisionConsumerTest {

    @Mock
    private ObjectMapper objectMapper;

    @Mock
    private RoutingDecisionService routingDecisionService;

    @InjectMocks
    private RoutingDecisionConsumer consumer;

    @Test
    void validPayloadIsDeserializedAndPassedToDecisionService() throws Exception {
        String payload = """
                {
                  "eventId": "40b50bd5-d139-489f-ad30-83c95ee1af44",
                  "ticketId": 42,
                  "outcome": "SELECTED",
                  "selectedAgentId": 17,
                  "decidedAt": "2026-12-26T04:30:01Z"
                }
                """;

        RoutingDecided event = new RoutingDecided(
                UUID.fromString("40b50bd5-d139-489f-ad30-83c95ee1af44"),
                42L,
                RoutingOutcome.SELECTED,
                17L,
                Instant.parse("2026-12-26T04:30:01Z")
        );

        when(objectMapper.readValue(payload, RoutingDecided.class))
                .thenReturn(event);

        consumer.consume(payload);

        verify(objectMapper).readValue(payload, RoutingDecided.class);
        verify(routingDecisionService).applyDecision(event);
    }

    @Test
    void deserializationFailureIsPropagated() throws Exception {
        String invalidPayload = "{not-valid-json}";

        when(objectMapper.readValue(
                eq(invalidPayload),
                eq(RoutingDecided.class)
        )).thenThrow(new IllegalArgumentException("Invalid JSON"));

        assertThrows(
                IllegalArgumentException.class,
                () -> consumer.consume(invalidPayload)
        );

        verifyNoInteractions(routingDecisionService);
    }

    @Test
    void decisionServiceFailureIsNotSwallowedByConsumer() throws Exception {
        String payload = """
                {
                  "eventId": "40b50bd5-d139-489f-ad30-83c95ee1af44",
                  "ticketId": 42,
                  "outcome": "SELECTED",
                  "selectedAgentId": 17,
                  "decidedAt": "2026-12-26T04:30:01Z"
                }
                """;

        RoutingDecided event = new RoutingDecided(
                UUID.fromString("40b50bd5-d139-489f-ad30-83c95ee1af44"),
                42L,
                RoutingOutcome.SELECTED,
                17L,
                Instant.parse("2026-12-26T04:30:01Z")
        );

        when(objectMapper.readValue(payload, RoutingDecided.class))
                .thenReturn(event);

        doThrow(new IllegalStateException("Database temporarily unavailable"))
                .when(routingDecisionService)
                .applyDecision(event);

        assertThrows(
                IllegalStateException.class,
                () -> consumer.consume(payload)
        );

        verify(routingDecisionService).applyDecision(event);
    }
}
