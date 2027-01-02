package com.runtimerangers.sla.dto.response;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AgentSlaQueueItemResponseTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void serializesBulkSlaSummaryWithUtcTimestampsAndAlertContract() {
        AgentSlaQueueItemResponse item = new AgentSlaQueueItemResponse(
                42L,
                "TKT-42",
                "Payment gateway timeout",
                "IN_PROGRESS",
                "HIGH",
                Instant.parse("2026-12-30T11:30:00Z"),
                Instant.parse("2026-12-30T12:00:00Z"),
                null,
                "DUE_SOON",
                null,
                List.of(new SlaAlertResponse("WARNING", Instant.parse("2026-12-30T11:30:00Z")))
        );

        String json = objectMapper.writeValueAsString(item);

        assertThat(json).contains("\"ticketId\":42");
        assertThat(json).contains("\"ticketCode\":\"TKT-42\"");
        assertThat(json).contains("\"ticketStatus\":\"IN_PROGRESS\"");
        assertThat(json).contains("\"priority\":\"HIGH\"");
        assertThat(json).contains("\"warnAt\":\"2026-12-30T11:30:00Z\"");
        assertThat(json).contains("\"dueAt\":\"2026-12-30T12:00:00Z\"");
        assertThat(json).contains("\"status\":\"DUE_SOON\"");
        assertThat(json).contains("\"kind\":\"WARNING\"");
    }

    @Test
    void representsMissingSlaRecordSafely() {
        AgentSlaQueueItemResponse unavailable = new AgentSlaQueueItemResponse(
                99L,
                "TKT-99",
                "Unprocessed ticket",
                "ASSIGNED",
                null,
                null,
                null,
                null,
                "SLA_UNAVAILABLE",
                null,
                List.of()
        );

        assertThat(unavailable.status()).isEqualTo("SLA_UNAVAILABLE");
        assertThat(unavailable.dueAt()).isNull();
        assertThat(unavailable.outcome()).isNull();
        assertThat(unavailable.alerts()).isEmpty();
    }
}
