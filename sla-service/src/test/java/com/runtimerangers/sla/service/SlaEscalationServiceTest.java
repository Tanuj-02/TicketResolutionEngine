package com.runtimerangers.sla.service;

import com.runtimerangers.sla.dto.response.EscalationStatus;
import com.runtimerangers.sla.dto.response.SlaEscalationPageResponse;
import com.runtimerangers.sla.entity.TicketDeadline;
import com.runtimerangers.sla.exception.BadRequestException;
import com.runtimerangers.sla.repository.TicketDeadlineRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SlaEscalationServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-27T12:20:00Z");

    @Mock
    private TicketDeadlineRepository ticketDeadlineRepository;

    private SlaEscalationService service;

    @BeforeEach
    void setUp() {
        service = new SlaEscalationService(ticketDeadlineRepository, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void getEscalations_mapsActiveBreachAndResolvedLateWithExactOverdueMinutesAndSummary() {
        TicketDeadline active = deadline(1042L, "CRITICAL", Instant.parse("2026-12-27T08:00:00Z"), null);
        TicketDeadline resolvedLate = deadline(1025L, "MEDIUM", Instant.parse("2026-12-27T07:00:00Z"), Instant.parse("2026-12-27T07:45:00Z"));

        PageRequest pageable = PageRequest.of(0, 10);
        when(ticketDeadlineRepository.findAllEscalations(NOW, null, pageable))
                .thenReturn(new PageImpl<>(List.of(active, resolvedLate), pageable, 2));
        when(ticketDeadlineRepository.countActiveBreaches(NOW, null)).thenReturn(1L);
        when(ticketDeadlineRepository.countResolvedLate(null)).thenReturn(1L);

        SlaEscalationPageResponse response = service.getEscalations(0, 10, null, null);

        assertThat(response.page()).isZero();
        assertThat(response.size()).isEqualTo(10);
        assertThat(response.totalElements()).isEqualTo(2);
        assertThat(response.totalPages()).isEqualTo(1);
        assertThat(response.summary().activeBreaches()).isEqualTo(1);
        assertThat(response.summary().resolvedLateTickets()).isEqualTo(1);

        assertThat(response.content()).hasSize(2);
        assertThat(response.content().get(0).ticketId()).isEqualTo(1042L);
        assertThat(response.content().get(0).ticketReference()).isEqualTo("TKT-1042");
        assertThat(response.content().get(0).status()).isEqualTo(EscalationStatus.ACTIVE);
        assertThat(response.content().get(0).overdueDurationMinutes()).isEqualTo(260L);

        assertThat(response.content().get(1).ticketId()).isEqualTo(1025L);
        assertThat(response.content().get(1).status()).isEqualTo(EscalationStatus.RESOLVED_LATE);
        assertThat(response.content().get(1).overdueDurationMinutes()).isEqualTo(45L);
    }

    @Test
    void getEscalations_routesStatusAndPriorityFiltersCorrectly() {
        TicketDeadline highActive = deadline(1038L, "HIGH", Instant.parse("2026-12-27T10:10:00Z"), null);
        PageRequest pageable = PageRequest.of(0, 10);

        when(ticketDeadlineRepository.findActiveEscalations(NOW, "HIGH", pageable))
                .thenReturn(new PageImpl<>(List.of(highActive), pageable, 1));
        when(ticketDeadlineRepository.countActiveBreaches(NOW, "HIGH")).thenReturn(1L);
        when(ticketDeadlineRepository.countResolvedLate("HIGH")).thenReturn(0L);

        SlaEscalationPageResponse response = service.getEscalations(0, 10, "high", "active");

        verify(ticketDeadlineRepository).findActiveEscalations(NOW, "HIGH", pageable);
        assertThat(response.content()).hasSize(1);
        assertThat(response.content().get(0).priority()).isEqualTo("HIGH");
        assertThat(response.content().get(0).overdueDurationMinutes()).isEqualTo(130L);
    }

    @Test
    void getEscalations_rejectsInvalidPaginationAndFilters() {
        assertThatThrownBy(() -> service.getEscalations(-1, 10, null, null))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Page index must be zero or positive.");

        assertThatThrownBy(() -> service.getEscalations(0, 0, null, null))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Page size must be between 1 and 100.");

        assertThatThrownBy(() -> service.getEscalations(0, 10, "URGENT", null))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Unsupported priority filter");

        assertThatThrownBy(() -> service.getEscalations(0, 10, null, "CLOSED"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Unsupported status filter");
    }

    private TicketDeadline deadline(Long id, String priority, Instant dueAt, Instant resolvedAt) {
        TicketDeadline d = new TicketDeadline();
        ReflectionTestUtils.setField(d, "ticketId", id);
        ReflectionTestUtils.setField(d, "priority", priority);
        ReflectionTestUtils.setField(d, "createdAt", dueAt.minusSeconds(1800));
        ReflectionTestUtils.setField(d, "warnAt", dueAt.minusSeconds(600));
        ReflectionTestUtils.setField(d, "dueAt", dueAt);
        ReflectionTestUtils.setField(d, "resolvedAt", resolvedAt);
        return d;
    }
}
