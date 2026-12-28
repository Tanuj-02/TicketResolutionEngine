package com.runtimerangers.sla.service;

import com.runtimerangers.sla.dto.response.TicketSlaResponse;
import com.runtimerangers.sla.entity.SlaAlert;
import com.runtimerangers.sla.entity.TicketDeadline;
import com.runtimerangers.sla.repository.SlaAlertRepository;
import com.runtimerangers.sla.repository.TicketDeadlineRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TicketSlaServiceTest {

    @Mock
    private TicketDeadlineRepository ticketDeadlineRepository;

    @Mock
    private SlaAlertRepository slaAlertRepository;

    private TicketSlaService serviceAt(String isoNow) {
        return new TicketSlaService(
                ticketDeadlineRepository,
                slaAlertRepository,
                Clock.fixed(Instant.parse(isoNow), ZoneOffset.UTC)
        );
    }

    private TicketDeadline deadline(
            long ticketId,
            String createdAt,
            String warnAt,
            String dueAt,
            String resolvedAt
    ) {
        TicketDeadline d = new TicketDeadline();
        d.setTicketId(ticketId);
        d.setPriority("HIGH");
        d.setTargetMinutes(120);
        d.setWarningLeadMinutes(30);
        d.setCreatedAt(createdAt != null ? Instant.parse(createdAt) : null);
        d.setWarnAt(warnAt != null ? Instant.parse(warnAt) : null);
        d.setDueAt(dueAt != null ? Instant.parse(dueAt) : null);
        d.setResolvedAt(resolvedAt != null ? Instant.parse(resolvedAt) : null);
        return d;
    }

    private SlaAlert alert(long ticketId, String kind, String triggeredAt) {
        SlaAlert alert = new SlaAlert();
        ReflectionTestUtils.setField(alert, "ticketId", ticketId);
        ReflectionTestUtils.setField(alert, "kind", kind);
        ReflectionTestUtils.setField(alert, "triggeredAt", Instant.parse(triggeredAt));
        return alert;
    }

    @Test
    void returnsOnTrackBeforeWarningThreshold() {
        TicketDeadline d = deadline(1L, "2026-12-28T10:00:00Z", "2026-12-28T11:30:00Z", "2026-12-28T12:00:00Z", null);
        when(ticketDeadlineRepository.findById(1L)).thenReturn(Optional.of(d));
        when(slaAlertRepository.findByTicketIdOrderByTriggeredAtAscIdAsc(1L)).thenReturn(List.of());

        TicketSlaResponse response = serviceAt("2026-12-28T11:29:59Z").getTicketSla(1L);

        assertThat(response.status()).isEqualTo("ON_TRACK");
        assertThat(response.outcome()).isNull();
        assertThat(response.targetMinutes()).isEqualTo(120);
        assertThat(response.warningLeadMinutes()).isEqualTo(30);
        assertThat(response.alerts()).isEmpty();
    }

    @Test
    void returnsDueSoonAtExactWarningThresholdAndAtExactDueDeadline() {
        TicketDeadline d = deadline(2L, "2026-12-28T10:00:00Z", "2026-12-28T11:30:00Z", "2026-12-28T12:00:00Z", null);
        when(ticketDeadlineRepository.findById(2L)).thenReturn(Optional.of(d));
        when(slaAlertRepository.findByTicketIdOrderByTriggeredAtAscIdAsc(2L)).thenReturn(List.of());

        assertThat(serviceAt("2026-12-28T11:30:00Z").getTicketSla(2L).status()).isEqualTo("DUE_SOON");
        assertThat(serviceAt("2026-12-28T12:00:00Z").getTicketSla(2L).status()).isEqualTo("DUE_SOON");
    }

    @Test
    void returnsBreachedAfterDeadlineOrWhenBreachAlertExists() {
        TicketDeadline d = deadline(3L, "2026-12-28T10:00:00Z", "2026-12-28T11:30:00Z", "2026-12-28T12:00:00Z", null);
        when(ticketDeadlineRepository.findById(3L)).thenReturn(Optional.of(d));
        when(slaAlertRepository.findByTicketIdOrderByTriggeredAtAscIdAsc(3L)).thenReturn(List.of());

        assertThat(serviceAt("2026-12-28T12:00:01Z").getTicketSla(3L).status()).isEqualTo("BREACHED");

        SlaAlert breach = alert(3L, "BREACH", "2026-12-28T12:00:00Z");
        when(slaAlertRepository.findByTicketIdOrderByTriggeredAtAscIdAsc(3L)).thenReturn(List.of(breach));
        TicketSlaResponse response = serviceAt("2026-12-28T11:55:00Z").getTicketSla(3L);
        assertThat(response.status()).isEqualTo("BREACHED");
        assertThat(response.alerts()).hasSize(1);
        assertThat(response.alerts().getFirst().kind()).isEqualTo("BREACH");
    }

    @Test
    void returnsResolvedOnTimeAtExactDeadlineAndResolvedLateAfterDeadline() {
        TicketDeadline onTime = deadline(4L, "2026-12-28T10:00:00Z", "2026-12-28T11:30:00Z", "2026-12-28T12:00:00Z", "2026-12-28T12:00:00Z");
        when(ticketDeadlineRepository.findById(4L)).thenReturn(Optional.of(onTime));
        when(slaAlertRepository.findByTicketIdOrderByTriggeredAtAscIdAsc(4L)).thenReturn(List.of());

        TicketSlaResponse onTimeResp = serviceAt("2026-12-28T15:00:00Z").getTicketSla(4L);
        assertThat(onTimeResp.status()).isEqualTo("RESOLVED_ON_TIME");
        assertThat(onTimeResp.outcome()).isEqualTo("ON_TIME");

        TicketDeadline late = deadline(5L, "2026-12-28T10:00:00Z", "2026-12-28T11:30:00Z", "2026-12-28T12:00:00Z", "2026-12-28T12:00:01Z");
        when(ticketDeadlineRepository.findById(5L)).thenReturn(Optional.of(late));
        when(slaAlertRepository.findByTicketIdOrderByTriggeredAtAscIdAsc(5L)).thenReturn(List.of());

        TicketSlaResponse lateResp = serviceAt("2026-12-28T15:00:00Z").getTicketSla(5L);
        assertThat(lateResp.status()).isEqualTo("RESOLVED_LATE");
        assertThat(lateResp.outcome()).isEqualTo("LATE");
    }

    @Test
    void returnsPendingCreationWhenDueAtIsMissing() {
        TicketDeadline pending = deadline(6L, null, null, null, "2026-12-28T11:00:00Z");
        when(ticketDeadlineRepository.findById(6L)).thenReturn(Optional.of(pending));
        when(slaAlertRepository.findByTicketIdOrderByTriggeredAtAscIdAsc(6L)).thenReturn(List.of());

        TicketSlaResponse response = serviceAt("2026-12-28T12:00:00Z").getTicketSla(6L);
        assertThat(response.status()).isEqualTo("PENDING_CREATION");
        assertThat(response.outcome()).isNull();
    }

    @Test
    void throws404WhenSlaRecordIsMissing() {
        when(ticketDeadlineRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> serviceAt("2026-12-28T12:00:00Z").getTicketSla(99L))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }
}
