package com.runtimerangers.incident.service;

import com.runtimerangers.incident.dto.response.IncidentSummaryResponse;
import com.runtimerangers.incident.dto.response.PageResponse;
import com.runtimerangers.incident.enums.IncidentSeverity;
import com.runtimerangers.incident.enums.IncidentStatus;
import com.runtimerangers.incident.repository.ApplicationServiceRepository;
import com.runtimerangers.incident.repository.IncidentRepository;
import com.runtimerangers.incident.security.CurrentUser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IncidentSummaryServiceTest {

    private static final Long AGENT_ID = 42L;

    @Mock
    private IncidentRepository incidents;

    @Mock
    private ApplicationServiceRepository catalog;

    @Mock
    private ActivityRecorder activities;

    @Mock
    private AgentVerificationClient agentVerificationClient;

    @Mock
    private CurrentUser currentUser;

    @InjectMocks
    private IncidentService incidentService;

    private Authentication authentication(String role) {
        return new UsernamePasswordAuthenticationToken(
                "test@example.com",
                "not-used",
                List.of(new SimpleGrantedAuthority(role))
        );
    }

    private IncidentSummaryResponse sampleSummary(Long id, Long assignee) {
        return new IncidentSummaryResponse(
                id,
                "INC-101",
                "Payment API timeout",
                "Payments API",
                IncidentSeverity.P1,
                IncidentStatus.INVESTIGATING,
                assignee,
                Instant.parse("2026-12-23T09:30:00Z")
        );
    }

    @Test
    void summary_adminCanSeeAllMatchingIncidentsAndPaginationMetadata() {
        var pageable = PageRequest.of(0, 20);
        var summary = sampleSummary(10L, AGENT_ID);
        Page<IncidentSummaryResponse> repositoryPage =
                new PageImpl<>(List.of(summary), pageable, 1);

        when(incidents.searchSummary(
                null, null, null, null, null, pageable
        )).thenReturn(repositoryPage);

        PageResponse<IncidentSummaryResponse> result =
                incidentService.summary(
                        authentication("ROLE_ADMIN"),
                        null,
                        null,
                        null,
                        null,
                        0,
                        20
                );

        assertThat(result.content()).containsExactly(summary);
        assertThat(result.page()).isZero();
        assertThat(result.size()).isEqualTo(20);
        assertThat(result.totalElements()).isEqualTo(1);

        verify(incidents).searchSummary(
                null, null, null, null, null, pageable
        );
        verifyNoInteractions(currentUser);
    }

    @Test
    void summary_agentIsScopedToAuthenticatedUserBeforePagination() {
        var pageable = PageRequest.of(0, 10);
        var summary = sampleSummary(10L, AGENT_ID);

        when(currentUser.getUserId()).thenReturn(AGENT_ID);
        when(incidents.searchSummary(
                IncidentStatus.INVESTIGATING,
                IncidentSeverity.P1,
                7L,
                AGENT_ID,
                AGENT_ID,
                pageable
        )).thenReturn(new PageImpl<>(List.of(summary), pageable, 1));

        PageResponse<IncidentSummaryResponse> result =
                incidentService.summary(
                        authentication("ROLE_AGENT"),
                        IncidentStatus.INVESTIGATING,
                        IncidentSeverity.P1,
                        7L,
                        AGENT_ID,
                        0,
                        10
                );

        assertThat(result.content()).containsExactly(summary);
        assertThat(result.content().get(0).assignee()).isEqualTo(AGENT_ID);
        assertThat(result.totalElements()).isEqualTo(1);

        verify(currentUser).getUserId();
        verify(incidents).searchSummary(
                IncidentStatus.INVESTIGATING,
                IncidentSeverity.P1,
                7L,
                AGENT_ID,
                AGENT_ID,
                pageable
        );
    }

    @Test
    void summary_agentRequestedAssigneeFilterCannotRemoveAuthenticatedScope() {
        var pageable = PageRequest.of(0, 10);
        Long anotherAgentId = 50L;

        when(currentUser.getUserId()).thenReturn(AGENT_ID);
        when(incidents.searchSummary(
                null, null, null, anotherAgentId, AGENT_ID, pageable
        )).thenReturn(Page.empty(pageable));

        PageResponse<IncidentSummaryResponse> result =
                incidentService.summary(
                        authentication("ROLE_AGENT"),
                        null,
                        null,
                        null,
                        anotherAgentId,
                        0,
                        10
                );

        assertThat(result.content()).isEmpty();
        assertThat(result.totalElements()).isZero();

        // Both values reach the repository: the requested filter is 50,
        // while the security scope is always the authenticated agent ID 42.
        verify(incidents).searchSummary(
                null, null, null, anotherAgentId, AGENT_ID, pageable
        );
    }

    @Test
    void summary_returnsEmptyPageWhenNoIncidentsMatch() {
        var pageable = PageRequest.of(1, 20);
        when(incidents.searchSummary(
                IncidentStatus.CLOSED,
                IncidentSeverity.P4,
                999L,
                null,
                null,
                pageable
        )).thenReturn(Page.empty(pageable));

        PageResponse<IncidentSummaryResponse> result =
                incidentService.summary(
                        authentication("ROLE_ADMIN"),
                        IncidentStatus.CLOSED,
                        IncidentSeverity.P4,
                        999L,
                        null,
                        1,
                        20
                );

        assertThat(result.content()).isEmpty();
        assertThat(result.page()).isEqualTo(1);
        assertThat(result.size()).isEqualTo(20);
        assertThat(result.totalElements()).isZero();
    }

    @Test
    void summary_rejectsOrdinaryUser() {
        assertThatThrownBy(() -> incidentService.summary(
                authentication("ROLE_USER"),
                null,
                null,
                null,
                null,
                0,
                20
        ))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(exception -> assertThat(
                        ((ResponseStatusException) exception).getStatusCode()
                ).isEqualTo(HttpStatus.FORBIDDEN));

        verifyNoInteractions(incidents, currentUser);
    }
}
