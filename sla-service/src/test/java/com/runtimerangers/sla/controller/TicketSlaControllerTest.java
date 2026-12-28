package com.runtimerangers.sla.controller;

import com.runtimerangers.sla.config.JwtConfig;
import com.runtimerangers.sla.config.SecurityConfig;
import com.runtimerangers.sla.dto.response.SlaAlertResponse;
import com.runtimerangers.sla.dto.response.TicketSlaResponse;
import com.runtimerangers.sla.exception.GlobalExceptionHandler;
import com.runtimerangers.sla.service.TicketSlaAccessService;
import com.runtimerangers.sla.service.TicketSlaService;
import org.junit.jupiter.api.Test;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = TicketSlaController.class)
@Import({SecurityConfig.class, JwtConfig.class, GlobalExceptionHandler.class})
@ActiveProfiles("test")
class TicketSlaControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TicketSlaAccessService ticketSlaAccessService;

    @MockitoBean
    private TicketSlaService ticketSlaService;

    @Value("${jwt.secret}")
    private String jwtSecret;

    private TicketSlaResponse sampleResponse(long ticketId) {
        return new TicketSlaResponse(
                ticketId,
                "HIGH",
                120,
                30,
                Instant.parse("2026-12-28T10:00:00Z"),
                Instant.parse("2026-12-28T11:30:00Z"),
                Instant.parse("2026-12-28T12:00:00Z"),
                null,
                "DUE_SOON",
                null,
                List.of(new SlaAlertResponse("WARNING", Instant.parse("2026-12-28T11:30:00Z")))
        );
    }

    @Test
    void authorizedRolesCanFetchTicketSlaDetails() throws Exception {
        doNothing().when(ticketSlaAccessService).verifyCanReadTicketSla(eq(42L), any());
        when(ticketSlaService.getTicketSla(42L)).thenReturn(sampleResponse(42L));

        for (String role : List.of("USER", "AGENT", "ADMIN")) {
            mockMvc.perform(get("/api/sla/tickets/42")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + signedJwt(7L, role)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.ticketId").value(42))
                    .andExpect(jsonPath("$.priority").value("HIGH"))
                    .andExpect(jsonPath("$.targetMinutes").value(120))
                    .andExpect(jsonPath("$.warningLeadMinutes").value(30))
                    .andExpect(jsonPath("$.status").value("DUE_SOON"))
                    .andExpect(jsonPath("$.alerts[0].kind").value("WARNING"));
        }
    }

    @Test
    void unauthorizedUserReturns403AndDoesNotReadSlaRecord() throws Exception {
        doThrow(new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "You do not have permission to view SLA details for this ticket."
        )).when(ticketSlaAccessService).verifyCanReadTicketSla(eq(42L), any());

        mockMvc.perform(get("/api/sla/tickets/42")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + signedJwt(99L, "USER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("You do not have permission to view SLA details for this ticket."));

        verifyNoInteractions(ticketSlaService);
    }

    @Test
    void unauthenticatedAndMalformedJwtReturn401() throws Exception {
        mockMvc.perform(get("/api/sla/tickets/42"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Authentication is required or the JWT is invalid."));

        mockMvc.perform(get("/api/sla/tickets/42")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer invalid.jwt.token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Authentication is required or the JWT is invalid."));

        verifyNoInteractions(ticketSlaAccessService, ticketSlaService);
    }

    @Test
    void missingTicketAndMissingSlaRecordReturn404() throws Exception {
        doThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Ticket not found."))
                .when(ticketSlaAccessService).verifyCanReadTicketSla(eq(404L), any());

        mockMvc.perform(get("/api/sla/tickets/404")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + signedJwt(1L, "ADMIN")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Ticket not found."));

        doNothing().when(ticketSlaAccessService).verifyCanReadTicketSla(eq(405L), any());
        when(ticketSlaService.getTicketSla(405L))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "SLA record not found for this ticket."));

        mockMvc.perform(get("/api/sla/tickets/405")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + signedJwt(1L, "ADMIN")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("SLA record not found for this ticket."));
    }

    @Test
    void invalidTicketIdReturns400() throws Exception {
        mockMvc.perform(get("/api/sla/tickets/0")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + signedJwt(1L, "ADMIN")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Ticket ID must be a positive number."));

        mockMvc.perform(get("/api/sla/tickets/abc")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + signedJwt(1L, "ADMIN")))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(ticketSlaAccessService, ticketSlaService);
    }

    @Test
    void backendUnavailableReturns503() throws Exception {
        doThrow(new ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "Cannot connect to ticket backend to verify access."
        )).when(ticketSlaAccessService).verifyCanReadTicketSla(eq(42L), any());

        mockMvc.perform(get("/api/sla/tickets/42")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + signedJwt(7L, "AGENT")))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value("Cannot connect to ticket backend to verify access."));

        verify(ticketSlaAccessService).verifyCanReadTicketSla(eq(42L), any());
        verifyNoInteractions(ticketSlaService);
    }

    private String signedJwt(long userId, String role) throws Exception {
        long nowSeconds = Instant.now().getEpochSecond();
        String header = base64Url("{\"alg\":\"HS256\",\"typ\":\"JWT\"}");
        String payload = base64Url(
                "{\"sub\":\"user@example.com\",\"iss\":\"ticket-resolution-engine\",\"userId\":"
                        + userId + ",\"role\":\"" + role + "\",\"iat\":" + nowSeconds
                        + ",\"exp\":" + (nowSeconds + 3600) + "}"
        );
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
