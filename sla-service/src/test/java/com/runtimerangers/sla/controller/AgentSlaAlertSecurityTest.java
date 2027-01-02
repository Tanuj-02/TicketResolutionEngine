package com.runtimerangers.sla.controller;

import com.runtimerangers.sla.client.TicketAccessClient;
import com.runtimerangers.sla.client.TicketAccessClient.AssignedTicketRef;
import com.runtimerangers.sla.config.JwtConfig;
import com.runtimerangers.sla.config.SecurityConfig;
import com.runtimerangers.sla.dto.response.AgentSlaAlertItemResponse;
import com.runtimerangers.sla.dto.response.AgentSlaAlertPageResponse;
import com.runtimerangers.sla.dto.response.AgentSlaAlertSummaryResponse;
import com.runtimerangers.sla.dto.response.AgentSlaAlertType;
import com.runtimerangers.sla.exception.GlobalExceptionHandler;
import com.runtimerangers.sla.service.AgentSlaAlertService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AgentSlaAlertController.class)
@Import({SecurityConfig.class, JwtConfig.class, GlobalExceptionHandler.class})
@ActiveProfiles("test")
class AgentSlaAlertSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TicketAccessClient ticketAccessClient;

    @MockitoBean
    private AgentSlaAlertService agentSlaAlertService;

    @Value("${jwt.secret}")
    private String jwtSecret;

    @Test
    @SuppressWarnings("unchecked")
    void agentJwtReturnsOnlyOwnAssignedTicketAlertsAndIgnoresSpoofedAgentId() throws Exception {
        AssignedTicketRef ownTicket = new AssignedTicketRef(42L, "TKT-42", "VPN outage", "IN_PROGRESS", 7L);
        AssignedTicketRef otherAgentsTicket = new AssignedTicketRef(99L, "TKT-99", "Other issue", "IN_PROGRESS", 88L);
        when(ticketAccessClient.getAssignedTicketsForCurrentAgent(anyString()))
                .thenReturn(List.of(ownTicket, otherAgentsTicket));

        when(agentSlaAlertService.getAlerts(any(), eq(0), eq(10), any(), any(), any(), any(), eq(false), eq("dueAt"), eq("asc")))
                .thenReturn(new AgentSlaAlertPageResponse(
                        List.of(new AgentSlaAlertItemResponse(
                                42L, "TKT-42", "VPN outage", "IN_PROGRESS", "HIGH",
                                AgentSlaAlertType.WARNING, true, "DUE_SOON", null,
                                Instant.parse("2027-01-02T11:30:00Z"),
                                Instant.parse("2027-01-02T12:00:00Z"),
                                null, null, List.of()
                        )),
                        0, 10, 1L, 1,
                        new AgentSlaAlertSummaryResponse(1L, 0L, 1L)
                ));

        mockMvc.perform(get("/api/sla/agents/me/alerts")
                        .param("agentId", "88")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + signedJwt(7L, "AGENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].ticketId").value(42))
                .andExpect(jsonPath("$.content[0].alertType").value("WARNING"));

        ArgumentCaptor<List<AssignedTicketRef>> captor = ArgumentCaptor.forClass(List.class);
        verify(agentSlaAlertService).getAlerts(captor.capture(), eq(0), eq(10), any(), any(), any(), any(), eq(false), eq("dueAt"), eq("asc"));
        assertThat(captor.getValue()).containsExactly(ownTicket);
    }

    @Test
    void userAndAdminRolesReturn403WithoutAccessingTicketData() throws Exception {
        for (String role : List.of("USER", "ADMIN")) {
            mockMvc.perform(get("/api/sla/agents/me/alerts")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + signedJwt(1L, role)))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.message").value("You do not have permission to perform this action."));
        }

        verifyNoInteractions(ticketAccessClient, agentSlaAlertService);
    }

    @Test
    void unauthenticatedMalformedAndMissingUserIdJwtReturn401() throws Exception {
        mockMvc.perform(get("/api/sla/agents/me/alerts"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Authentication is required or the JWT is invalid."));

        mockMvc.perform(get("/api/sla/agents/me/alerts")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer invalid.jwt.token"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/sla/agents/me/alerts")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + signedJwtWithoutUserId("AGENT")))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(ticketAccessClient, agentSlaAlertService);
    }

    @Test
    void backendUnavailableReturns503() throws Exception {
        when(ticketAccessClient.getAssignedTicketsForCurrentAgent(anyString()))
                .thenThrow(new ResponseStatusException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "Cannot connect to ticket backend to retrieve assigned tickets."
                ));

        mockMvc.perform(get("/api/sla/agents/me/alerts")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + signedJwt(7L, "AGENT")))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value("Cannot connect to ticket backend to retrieve assigned tickets."));

        verifyNoInteractions(agentSlaAlertService);
    }

    private String signedJwt(long userId, String role) throws Exception {
        long nowSeconds = Instant.now().getEpochSecond();
        return sign("{\"sub\":\"agent@example.com\",\"iss\":\"ticket-resolution-engine\",\"userId\":"
                + userId + ",\"role\":\"" + role + "\",\"iat\":" + nowSeconds
                + ",\"exp\":" + (nowSeconds + 3600) + "}");
    }

    private String signedJwtWithoutUserId(String role) throws Exception {
        long nowSeconds = Instant.now().getEpochSecond();
        return sign("{\"sub\":\"agent@example.com\",\"iss\":\"ticket-resolution-engine\",\"role\":\""
                + role + "\",\"iat\":" + nowSeconds + ",\"exp\":" + (nowSeconds + 3600) + "}");
    }

    private String sign(String payloadJson) throws Exception {
        String header = base64Url("{\"alg\":\"HS256\",\"typ\":\"JWT\"}");
        String payload = base64Url(payloadJson);
        String signingInput = header + "." + payload;

        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(Base64.getDecoder().decode(jwtSecret), "HmacSHA256"));
        String signature = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(mac.doFinal(signingInput.getBytes(StandardCharsets.UTF_8)));
        return signingInput + "." + signature;
    }

    private String base64Url(String value) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }
}
