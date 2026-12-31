
package com.runtimerangers.routing.service;

import com.runtimerangers.routing.config.JwtConfig;
import com.runtimerangers.routing.config.SecurityConfig;
import com.runtimerangers.routing.controller.RoutingDiagnosticsController;
import com.runtimerangers.routing.dto.response.RoutingAttemptResponse;
import com.runtimerangers.routing.entity.RoutingOutcome;
import com.runtimerangers.routing.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = RoutingDiagnosticsController.class)
@Import({SecurityConfig.class, JwtConfig.class, GlobalExceptionHandler.class})
@ActiveProfiles("test")
class RoutingDiagnosticsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RoutingDiagnosticsService diagnosticsService;

    @Test
    void getAttempts_adminJwt_returns200WithRoutingDetails() throws Exception {

        RoutingAttemptResponse attempt = new RoutingAttemptResponse(
                "event-100",
                100L,
                RoutingOutcome.SELECTED,
                5L,
                Instant.parse("2026-12-31T10:00:00Z")
        );

        when(diagnosticsService.getAttemptsByTicketId(eq(100L), any()))
                .thenReturn(new org.springframework.data.domain.PageImpl<>(
                        java.util.List.of(attempt),
                        PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "decidedAt")),
                        1
                ));

        mockMvc.perform(get("/api/routing/admin/tickets/100/attempts")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_ADMIN")
                        )))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].eventId").value("event-100"))
                .andExpect(jsonPath("$.content[0].ticketId").value(100))
                .andExpect(jsonPath("$.content[0].outcome").value("SELECTED"))
                .andExpect(jsonPath("$.content[0].selectedAgentId").value(5))
                .andExpect(jsonPath("$.content[0].decidedAt")
                        .value("2026-12-31T10:00:00Z"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void getAttempts_noAttempts_returns200WithEmptyPage() throws Exception {

        when(diagnosticsService.getAttemptsByTicketId(eq(999L), any()))
                .thenReturn(Page.empty(
                        PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "decidedAt"))
                ));

        mockMvc.perform(get("/api/routing/admin/tickets/999/attempts")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_ADMIN")
                        )))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.totalPages").value(0));
    }

    @Test
    void getAttempts_nonAdminJwt_returns403() throws Exception {

        mockMvc.perform(get("/api/routing/admin/tickets/100/attempts")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_AGENT")
                        )))
                .andExpect(status().isForbidden());
    }

    @Test
    void getAttempts_unauthenticated_returns401() throws Exception {

        mockMvc.perform(get("/api/routing/admin/tickets/100/attempts"))
                .andExpect(status().isUnauthorized());
    }
}

