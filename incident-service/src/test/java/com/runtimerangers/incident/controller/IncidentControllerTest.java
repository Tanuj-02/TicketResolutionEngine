package com.runtimerangers.incident.controller;

import com.runtimerangers.incident.config.SecurityConfig;
import com.runtimerangers.incident.dto.response.IncidentResponse;
import com.runtimerangers.incident.dto.response.PageResponse;
import com.runtimerangers.incident.enums.IncidentSeverity;
import com.runtimerangers.incident.enums.IncidentStatus;
import com.runtimerangers.incident.service.IncidentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(IncidentController.class)
@Import(SecurityConfig.class)
class IncidentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private IncidentService incidentService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    private IncidentResponse sampleResponse(Long id, IncidentStatus status) {
        return new IncidentResponse(
                id,
                "INC-101",
                "Timeout",
                "API timeout",
                7L,
                IncidentSeverity.P1,
                status,
                1L,
                42L,
                status == IncidentStatus.RESOLVED ? "Fixed connection pool" : null,
                Instant.parse("2026-12-22T10:00:00Z"),
                status != IncidentStatus.OPEN ? Instant.parse("2026-12-22T10:05:00Z") : null,
                status == IncidentStatus.RESOLVED ? Instant.parse("2026-12-22T10:30:00Z") : null,
                null,
                1L
        );
    }

    @Test
    void getAssignedIncidents_usesDefaultPaginationForAgent() throws Exception {
        PageResponse<IncidentResponse> response = new PageResponse<>(
                List.of(sampleResponse(10L, IncidentStatus.OPEN)),
                0,
                20,
                1
        );
        when(incidentService.getAssignedIncidents(PageRequest.of(0, 20))).thenReturn(response);

        mockMvc.perform(get("/api/incidents/assigned-to-me")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_AGENT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(10))
                .andExpect(jsonPath("$.content[0].applicationServiceId").value(7))
                .andExpect(jsonPath("$.content[0].assignedResponderId").value(42));

        verify(incidentService).getAssignedIncidents(PageRequest.of(0, 20));
    }

    @Test
    void getAssignedIncidents_rejectsInvalidPagination() throws Exception {
        mockMvc.perform(get("/api/incidents/assigned-to-me")
                        .param("page", "-1")
                        .param("size", "20")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_AGENT"))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/incidents/assigned-to-me")
                        .param("page", "0")
                        .param("size", "0")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_AGENT"))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/incidents/assigned-to-me")
                        .param("page", "0")
                        .param("size", "101")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_AGENT"))))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(incidentService);
    }

    @Test
    void getAssignedIncidents_returns401WhenUnauthenticated() throws Exception {
        mockMvc.perform(get("/api/incidents/assigned-to-me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void getAssignedIncidents_returns403ForNonAgentRole() throws Exception {
        mockMvc.perform(get("/api/incidents/assigned-to-me")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(incidentService);
    }
}
