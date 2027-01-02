package com.runtimerangers.routing.event;

import com.runtimerangers.routing.entity.RoutingOutcome;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class RoutingDecidedCapacityTest {

    private final UUID eventId = UUID.randomUUID();
    private final Instant decidedAt = Instant.parse("2026-12-31T10:00:00Z");

    @Test
    void selectedDecisionCarriesCapacityAndLegacyDecisionCanOmitIt() {
        var current = new RoutingDecided(eventId, 42, RoutingOutcome.SELECTED, 7L, decidedAt, 3);
        var legacy = new RoutingDecided(eventId, 42, RoutingOutcome.SELECTED, 7L, decidedAt);

        assertEquals(3, current.selectedCapacity());
        assertNull(legacy.selectedCapacity());
    }

    @Test
    void rejectsNonPositiveOrUnrelatedCapacity() {
        assertThrows(IllegalArgumentException.class, () ->
                new RoutingDecided(eventId, 42, RoutingOutcome.SELECTED, 7L, decidedAt, 0));
        assertThrows(IllegalArgumentException.class, () ->
                new RoutingDecided(eventId, 42, RoutingOutcome.AT_CAPACITY, null, decidedAt, 3));
    }

    @Test
    void olderJsonWithoutCapacityStillDeserializes() {
        String oldJson = """
                {"eventId":"5d785029-d6d4-4b6a-a715-0c7ecaed4b4c", "ticketId":42,
                 "outcome":"SELECTED", "selectedAgentId":7,
                 "decidedAt":"2026-12-31T10:00:00Z"}
                """;

        var oldEvent = new ObjectMapper().readValue(oldJson, RoutingDecided.class);

        assertEquals(RoutingOutcome.SELECTED, oldEvent.outcome());
        assertNull(oldEvent.selectedCapacity());
    }
}
