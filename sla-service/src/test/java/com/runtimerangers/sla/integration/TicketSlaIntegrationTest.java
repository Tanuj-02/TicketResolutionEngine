package com.runtimerangers.sla.integration;

import com.runtimerangers.sla.client.TicketAccessClient;
import com.runtimerangers.sla.client.TicketAccessClient.TicketAccessInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Base64;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:ticket_sla_details_test;MODE=MySQL;DB_CLOSE_DELAY=-1"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TicketSlaIntegrationTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-28T12:00:00Z");

    @TestConfiguration
    static class FixedClockConfig {
        @Bean
        @Primary
        Clock testClock() {
            return Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean
    private TicketAccessClient ticketAccessClient;

    @Value("${jwt.secret}")
    private String jwtSecret;

    @BeforeEach
    void resetDatabase() {
        jdbcTemplate.update("DELETE FROM sla_alerts");
        jdbcTemplate.update("DELETE FROM ticket_deadlines");
    }

    @Test
    void enforcesOwnerAgentAdminAuthorizationAndRejectsUnrelatedOrMissingTickets() throws Exception {
        insertDeadline(2001L, "HIGH", 120, 30,
                Instant.parse("2026-12-28T11:00:00Z"),
                Instant.parse("2026-12-28T12:30:00Z"),
                Instant.parse("2026-12-28T13:00:00Z"),
                null,
                "ON_TRACK");

        when(ticketAccessClient.getTicketAccess(eq(2001L), anyString()))
                .thenReturn(new TicketAccessInfo(2001L, 10L, 20L));
        when(ticketAccessClient.getTicketAccess(eq(2999L), anyString()))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Ticket not found."));

        // Unauthenticated -> 401
        mockMvc.perform(get("/api/sla/tickets/2001"))
                .andExpect(status().isUnauthorized());

        // Owner -> 200 ON_TRACK
        mockMvc.perform(get("/api/sla/tickets/2001")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + signedJwt(10L, "USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ticketId").value(2001))
                .andExpect(jsonPath("$.status").value("ON_TRACK"))
                .andExpect(jsonPath("$.targetMinutes").value(120))
                .andExpect(jsonPath("$.warningLeadMinutes").value(30));

        // Assigned agent -> 200
        mockMvc.perform(get("/api/sla/tickets/2001")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + signedJwt(20L, "AGENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ticketId").value(2001));

        // Administrator -> 200
        mockMvc.perform(get("/api/sla/tickets/2001")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + signedJwt(1L, "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ticketId").value(2001));

        // Unrelated user -> 403
        mockMvc.perform(get("/api/sla/tickets/2001")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + signedJwt(99L, "USER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("You do not have permission to view SLA details for this ticket."));

        // Unassigned agent -> 403
        mockMvc.perform(get("/api/sla/tickets/2001")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + signedJwt(88L, "AGENT")))
                .andExpect(status().isForbidden());

        // Nonexistent ticket -> 404
        mockMvc.perform(get("/api/sla/tickets/2999")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + signedJwt(1L, "ADMIN")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Ticket not found."));
    }

    @Test
    void returnsPersistedDeadlineStatesAlertsAndMissingSla404() throws Exception {
        // Approaching deadline (warnAt == FIXED_NOW) -> DUE_SOON with persisted WARNING alert
        insertDeadline(3001L, "HIGH", 120, 30,
                Instant.parse("2026-12-28T10:30:00Z"),
                Instant.parse("2026-12-28T12:00:00Z"),
                Instant.parse("2026-12-28T12:30:00Z"),
                null,
                "ON_TRACK");
        insertAlert(3001L, "WARNING", Instant.parse("2026-12-28T12:00:00Z"));

        // Expired deadline -> BREACHED with persisted BREACH alert
        insertDeadline(3002L, "CRITICAL", 30, 10,
                Instant.parse("2026-12-28T11:00:00Z"),
                Instant.parse("2026-12-28T11:20:00Z"),
                Instant.parse("2026-12-28T11:30:00Z"),
                null,
                "ON_TRACK");
        insertAlert(3002L, "WARNING", Instant.parse("2026-12-28T11:20:00Z"));
        insertAlert(3002L, "BREACH", Instant.parse("2026-12-28T11:30:00Z"));

        // Resolved exactly at deadline -> RESOLVED_ON_TIME / ON_TIME
        insertDeadline(3003L, "MEDIUM", 480, 60,
                Instant.parse("2026-12-28T03:00:00Z"),
                Instant.parse("2026-12-28T10:00:00Z"),
                Instant.parse("2026-12-28T11:00:00Z"),
                Instant.parse("2026-12-28T11:00:00Z"),
                "RESOLVED_ON_TIME");

        // Resolved after deadline -> RESOLVED_LATE / LATE
        insertDeadline(3004L, "MEDIUM", 480, 60,
                Instant.parse("2026-12-28T03:00:00Z"),
                Instant.parse("2026-12-28T10:00:00Z"),
                Instant.parse("2026-12-28T11:00:00Z"),
                Instant.parse("2026-12-28T11:05:00Z"),
                "RESOLVED_LATE");

        // Ticket exists in ticket backend, no SLA row yet -> 404
        when(ticketAccessClient.getTicketAccess(eq(3001L), anyString()))
                .thenReturn(new TicketAccessInfo(3001L, 10L, 20L));
        when(ticketAccessClient.getTicketAccess(eq(3002L), anyString()))
                .thenReturn(new TicketAccessInfo(3002L, 10L, 20L));
        when(ticketAccessClient.getTicketAccess(eq(3003L), anyString()))
                .thenReturn(new TicketAccessInfo(3003L, 10L, 20L));
        when(ticketAccessClient.getTicketAccess(eq(3004L), anyString()))
                .thenReturn(new TicketAccessInfo(3004L, 10L, 20L));
        when(ticketAccessClient.getTicketAccess(eq(3099L), anyString()))
                .thenReturn(new TicketAccessInfo(3099L, 10L, 20L));

        String agentAuth = "Bearer " + signedJwt(20L, "AGENT");

        mockMvc.perform(get("/api/sla/tickets/3001").header(HttpHeaders.AUTHORIZATION, agentAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DUE_SOON"))
                .andExpect(jsonPath("$.outcome").doesNotExist())
                .andExpect(jsonPath("$.alerts.length()").value(1))
                .andExpect(jsonPath("$.alerts[0].kind").value("WARNING"));

        mockMvc.perform(get("/api/sla/tickets/3002").header(HttpHeaders.AUTHORIZATION, agentAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("BREACHED"))
                .andExpect(jsonPath("$.alerts.length()").value(2))
                .andExpect(jsonPath("$.alerts[0].kind").value("WARNING"))
                .andExpect(jsonPath("$.alerts[1].kind").value("BREACH"));

        mockMvc.perform(get("/api/sla/tickets/3003").header(HttpHeaders.AUTHORIZATION, agentAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED_ON_TIME"))
                .andExpect(jsonPath("$.outcome").value("ON_TIME"));

        mockMvc.perform(get("/api/sla/tickets/3004").header(HttpHeaders.AUTHORIZATION, agentAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED_LATE"))
                .andExpect(jsonPath("$.outcome").value("LATE"));

        mockMvc.perform(get("/api/sla/tickets/3099").header(HttpHeaders.AUTHORIZATION, agentAuth))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("SLA record not found for this ticket."));
    }

    private void insertDeadline(
            long ticketId,
            String priority,
            int targetMinutes,
            int warningLeadMinutes,
            Instant createdAt,
            Instant warnAt,
            Instant dueAt,
            Instant resolvedAt,
            String slaStatus
    ) {
        jdbcTemplate.update("""
                INSERT INTO ticket_deadlines(
                    ticket_id, priority, target_minutes, warning_lead_minutes,
                    created_at, warn_at, due_at, resolved_at, sla_status
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                ticketId,
                priority,
                targetMinutes,
                warningLeadMinutes,
                LocalDateTime.ofInstant(createdAt, ZoneOffset.UTC),
                LocalDateTime.ofInstant(warnAt, ZoneOffset.UTC),
                LocalDateTime.ofInstant(dueAt, ZoneOffset.UTC),
                resolvedAt == null ? null : LocalDateTime.ofInstant(resolvedAt, ZoneOffset.UTC),
                slaStatus
        );
    }

    private void insertAlert(long ticketId, String kind, Instant triggeredAt) {
        jdbcTemplate.update("""
                INSERT INTO sla_alerts(ticket_id, kind, triggered_at)
                VALUES (?, ?, ?)
                """,
                ticketId,
                kind,
                LocalDateTime.ofInstant(triggeredAt, ZoneOffset.UTC)
        );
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
