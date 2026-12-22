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
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;
import com.runtimerangers.incident.service.IncidentAssignmentService;
import com.runtimerangers.incident.service.IncidentClosureService;

import java.time.Instant;
import java.util.List;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
    private IncidentAssignmentService assignmentService;

    @MockitoBean
    private IncidentClosureService closureService;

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

    @Test
    void acknowledgeIncident_returnsUpdatedIncidentForAgent() throws Exception {
        when(incidentService.acknowledgeIncident(10L))
                .thenReturn(sampleResponse(10L, IncidentStatus.ACKNOWLEDGED));

        mockMvc.perform(post("/api/incidents/10/acknowledge")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_AGENT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.status").value("ACKNOWLEDGED"));

        verify(incidentService).acknowledgeIncident(10L);
    }

    @Test
    void acknowledgeIncident_returns401WhenUnauthenticated() throws Exception {
        mockMvc.perform(post("/api/incidents/10/acknowledge"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void acknowledgeIncident_returns403ForNonAgentRole() throws Exception {
        mockMvc.perform(post("/api/incidents/10/acknowledge")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(incidentService);
    }

    @Test
    void acknowledgeIncident_maps404And409AndOptimisticLockConflict() throws Exception {
        when(incidentService.acknowledgeIncident(99L))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Incident not found"));
        mockMvc.perform(post("/api/incidents/99/acknowledge")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_AGENT"))))
                .andExpect(status().isNotFound());

        when(incidentService.acknowledgeIncident(11L))
                .thenThrow(new ResponseStatusException(HttpStatus.CONFLICT, "Expected OPEN but incident is ACKNOWLEDGED"));
        mockMvc.perform(post("/api/incidents/11/acknowledge")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_AGENT"))))
                .andExpect(status().isConflict());

        when(incidentService.acknowledgeIncident(12L))
                .thenThrow(new ObjectOptimisticLockingFailureException("Incident", 12L));
        mockMvc.perform(post("/api/incidents/12/acknowledge")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_AGENT"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("Incident was modified by another request. Refresh and try again."));
    }

    @Test
    void investigateIncident_returnsUpdatedIncidentForAgent() throws Exception {
        when(incidentService.investigateIncident(10L))
                .thenReturn(sampleResponse(10L, IncidentStatus.INVESTIGATING));

        mockMvc.perform(post("/api/incidents/10/investigate")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_AGENT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.status").value("INVESTIGATING"));

        verify(incidentService).investigateIncident(10L);
    }

    @Test
    void investigateIncident_returns401And403And409() throws Exception {
        mockMvc.perform(post("/api/incidents/10/investigate"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/incidents/10/investigate")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isForbidden());

        when(incidentService.investigateIncident(11L))
                .thenThrow(new ResponseStatusException(HttpStatus.CONFLICT, "Expected ACKNOWLEDGED but incident is OPEN"));
        mockMvc.perform(post("/api/incidents/11/investigate")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_AGENT"))))
                .andExpect(status().isConflict());
    }

    @Test
    void addInvestigationNote_returnsUpdatedIncidentForValidNote() throws Exception {
        when(incidentService.addInvestigationNote(10L, "Found root cause"))
                .thenReturn(sampleResponse(10L, IncidentStatus.INVESTIGATING));

        mockMvc.perform(post("/api/incidents/10/notes")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_AGENT")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"note\":\"Found root cause\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.status").value("INVESTIGATING"));

        verify(incidentService).addInvestigationNote(10L, "Found root cause");
    }

    @Test
    void addInvestigationNote_validatesBlankAndOversizedNote() throws Exception {
        mockMvc.perform(post("/api/incidents/10/notes")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_AGENT")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"note\":\"   \"}"))
                .andExpect(status().isBadRequest());

        String tooLong = "x".repeat(1001);
        mockMvc.perform(post("/api/incidents/10/notes")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_AGENT")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"note\":\"" + tooLong + "\"}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(incidentService);
    }

    @Test
    void addInvestigationNote_returns401And403And409() throws Exception {
        mockMvc.perform(post("/api/incidents/10/notes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"note\":\"test\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/incidents/10/notes")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"note\":\"test\"}"))
                .andExpect(status().isForbidden());

        when(incidentService.addInvestigationNote(11L, "test"))
                .thenThrow(new ResponseStatusException(HttpStatus.CONFLICT, "Notes can only be added during investigation"));
        mockMvc.perform(post("/api/incidents/11/notes")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_AGENT")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"note\":\"test\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void resolveIncident_returnsUpdatedIncidentForValidResolution() throws Exception {
        when(incidentService.resolveIncident(10L, "Fixed connection pool"))
                .thenReturn(sampleResponse(10L, IncidentStatus.RESOLVED));

        mockMvc.perform(post("/api/incidents/10/resolve")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_AGENT")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"resolution\":\"Fixed connection pool\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.status").value("RESOLVED"))
                .andExpect(jsonPath("$.resolution").value("Fixed connection pool"));

        verify(incidentService).resolveIncident(10L, "Fixed connection pool");
    }

    @Test
    void resolveIncident_validatesBlankResolution() throws Exception {
        mockMvc.perform(post("/api/incidents/10/resolve")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_AGENT")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"resolution\":\"   \"}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(incidentService);
    }

    @Test
    void resolveIncident_returns401And403And409AndOptimisticLockConflict() throws Exception {
        mockMvc.perform(post("/api/incidents/10/resolve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"resolution\":\"Fixed\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/incidents/10/resolve")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"resolution\":\"Fixed\"}"))
                .andExpect(status().isForbidden());

        when(incidentService.resolveIncident(11L, "Fixed"))
                .thenThrow(new ResponseStatusException(HttpStatus.CONFLICT, "Expected INVESTIGATING but incident is OPEN"));
        mockMvc.perform(post("/api/incidents/11/resolve")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_AGENT")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"resolution\":\"Fixed\"}"))
                .andExpect(status().isConflict());

        when(incidentService.resolveIncident(12L, "Fixed"))
                .thenThrow(new ObjectOptimisticLockingFailureException("Incident", 12L));
        mockMvc.perform(post("/api/incidents/12/resolve")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_AGENT")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"resolution\":\"Fixed\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }
}
