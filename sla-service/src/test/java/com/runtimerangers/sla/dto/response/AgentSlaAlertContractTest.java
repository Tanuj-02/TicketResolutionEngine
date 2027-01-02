package com.runtimerangers.sla.dto.response;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AgentSlaAlertContractTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void serializesActiveBreachAlertWithUtcTimestampsAndPaginationMetadata() {
        AgentSlaAlertItemResponse item = new AgentSlaAlertItemResponse(
                42L,
                "TKT-42",
                "Gateway timeout",
                "IN_PROGRESS",
                "CRITICAL",
                AgentSlaAlertType.BREACH,
                true,
                "BREACHED",
                null,
                Instant.parse("2027-01-02T11:20:00Z"),
                Instant.parse("2027-01-02T11:30:00Z"),
                null,
                Instant.parse("2027-01-02T11:30:00Z"),
                List.of(new SlaAlertResponse("BREACH", Instant.parse("2027-01-02T11:30:00Z")))
        );

        AgentSlaAlertPageResponse page = new AgentSlaAlertPageResponse(
                List.of(item),
                0,
                10,
                1L,
                1,
                new AgentSlaAlertSummaryResponse(0L, 1L, 1L)
        );

        String json = objectMapper.writeValueAsString(page);

        assertThat(json).contains("\"ticketId\":42");
        assertThat(json).contains("\"alertType\":\"BREACH\"");
        assertThat(json).contains("\"active\":true");
        assertThat(json).contains("\"slaStatus\":\"BREACHED\"");
        assertThat(json).contains("\"dueAt\":\"2027-01-02T11:30:00Z\"");
        assertThat(json).contains("\"totalElements\":1");
        assertThat(json).contains("\"totalPages\":1");
        assertThat(json).contains("\"breachCount\":1");
        assertThat(json).contains("\"totalActive\":1");
    }

    @Test
    void distinguishesHistoricalResolvedLateAlertFromActiveAlert() {
        AgentSlaAlertItemResponse historical = new AgentSlaAlertItemResponse(
                55L,
                "TKT-55",
                "Resolved late ticket",
                "RESOLVED",
                "HIGH",
                AgentSlaAlertType.BREACH,
                false,
                "RESOLVED_LATE",
                "LATE",
                Instant.parse("2027-01-02T09:30:00Z"),
                Instant.parse("2027-01-02T10:00:00Z"),
                Instant.parse("2027-01-02T10:15:00Z"),
                Instant.parse("2027-01-02T10:00:00Z"),
                List.of(new SlaAlertResponse("BREACH", Instant.parse("2027-01-02T10:00:00Z")))
        );

        assertThat(historical.active()).isFalse();
        assertThat(historical.slaStatus()).isEqualTo("RESOLVED_LATE");
        assertThat(historical.outcome()).isEqualTo("LATE");
        assertThat(historical.resolvedAt()).isAfter(historical.dueAt());
    }
}
