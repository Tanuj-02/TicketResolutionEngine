package com.runtimerangers.incident.controller;

import com.runtimerangers.incident.config.SecurityConfig;
import com.runtimerangers.incident.dto.response.IncidentSummaryResponse;
import com.runtimerangers.incident.dto.response.PageResponse;
import com.runtimerangers.incident.enums.IncidentSeverity;
import com.runtimerangers.incident.enums.IncidentStatus;
import com.runtimerangers.incident.service.IncidentAssignmentService;
import com.runtimerangers.incident.service.IncidentClosureService;
import com.runtimerangers.incident.service.IncidentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(IncidentController.class)
@Import(SecurityConfig.class)
class IncidentSummaryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private IncidentService incidentService;

    @MockitoBean
    private IncidentAssignmentService assignmentService;

    @MockitoBean
    private IncidentClosureService closureService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    private IncidentSummaryResponse sampleSummary() {
        return new IncidentSummaryResponse(
                10L,
                "INC-101",
                "Payment API timeout",
                "Payments API",
                IncidentSeverity.P1,
                IncidentStatus.INVESTIGATING,
                42L,
                Instant.parse("2026-12-23T09:30:00Z")
        );
    }

    @Test
    void summary_returnsRequestedFiltersAndSummaryFieldsForAdmin() throws Exception {
        PageResponse<IncidentSummaryResponse> response = new PageResponse<>(
                List.of(sampleSummary()),
                0,
                10,
                1
        );

        when(incidentService.summary(
                any(),
                eq(IncidentStatus.INVESTIGATING),
                eq(IncidentSeverity.P1),
                eq(7L),
                eq(42L),
                eq(0),
                eq(10)
        )).thenReturn(response);

        mockMvc.perform(get("/api/incidents/summary")
                        .param("status", "INVESTIGATING")
                        .param("severity", "P1")
                        .param("applicationServiceId", "7")
                        .param("assignedResponderId", "42")
                        .param("page", "0")
                        .param("size", "10")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_ADMIN")
                        )))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(10))
                .andExpect(jsonPath("$.content[0].code").value("INC-101"))
                .andExpect(jsonPath("$.content[0].title").value("Payment API timeout"))
                .andExpect(jsonPath("$.content[0].service").value("Payments API"))
                .andExpect(jsonPath("$.content[0].severity").value("P1"))
                .andExpect(jsonPath("$.content[0].status").value("INVESTIGATING"))
                .andExpect(jsonPath("$.content[0].assignee").value(42));

        verify(incidentService).summary(
                any(),
                eq(IncidentStatus.INVESTIGATING),
                eq(IncidentSeverity.P1),
                eq(7L),
                eq(42L),
                eq(0),
                eq(10)
        );
    }

    @Test
    void summary_usesDefaultPaginationAndReturnsEmptyPage() throws Exception {
        PageResponse<IncidentSummaryResponse> emptyResponse =
                new PageResponse<>(List.of(), 0, 20, 0);

        when(incidentService.summary(
                any(), eq(null), eq(null), eq(null), eq(null), eq(0), eq(20)
        )).thenReturn(emptyResponse);

        mockMvc.perform(get("/api/incidents/summary")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_ADMIN")
                        )))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(0));

        verify(incidentService).summary(
                any(), eq(null), eq(null), eq(null), eq(null), eq(0), eq(20)
        );
    }

    @Test
    void summary_requiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/incidents/summary"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void summary_propagatesForbiddenForOrdinaryUser() throws Exception {
        when(incidentService.summary(
                any(), eq(null), eq(null), eq(null), eq(null), eq(0), eq(20)
        )).thenThrow(new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Incident access requires an admin or agent."
        ));

        mockMvc.perform(get("/api/incidents/summary")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_USER")
                        )))
                .andExpect(status().isForbidden());
    }
}
