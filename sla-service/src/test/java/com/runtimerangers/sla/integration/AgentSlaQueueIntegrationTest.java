package com.runtimerangers.sla.integration;

import com.runtimerangers.sla.client.TicketAccessClient;
import com.runtimerangers.sla.client.TicketAccessClient.AssignedTicketRef;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:agent_sla_queue_test;MODE=MySQL;DB_CLOSE_DELAY=-1"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AgentSlaQueueIntegrationTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-30T12:00:00Z");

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
    void enforcesAgentOnlyAccessAndReturnsEmptyQueueSafely() throws Exception {
        mockMvc.perform(get("/api/sla/agents/me/tickets"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/sla/agents/me/tickets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + signedJwt(2L, "USER")))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/sla/agents/me/tickets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + signedJwt(1L, "ADMIN")))
                .andExpect(status().isForbidden());

        when(ticketAccessClient.getAssignedTicketsForCurrentAgent(anyString())).thenReturn(List.of());

        mockMvc.perform(get("/api/sla/agents/me/tickets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + signedJwt(7L, "AGENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void returnsScopedBulkQueueWithAllSlaStatesAndExcludesOtherAgents() throws Exception {
        insertDeadline(4001L, "CRITICAL", 30, 10,
                Instant.parse("2026-12-30T11:00:00Z"),
                Instant.parse("2026-12-30T11:20:00Z"),
                Instant.parse("2026-12-30T11:30:00Z"),
                null,
                "ON_TRACK");
        insertAlert(4001L, "BREACH", Instant.parse("2026-12-30T11:30:00Z"));

        insertDeadline(4002L, "HIGH", 120, 30,
                Instant.parse("2026-12-30T10:30:00Z"),
                Instant.parse("2026-12-30T12:00:00Z"),
                Instant.parse("2026-12-30T12:30:00Z"),
                null,
                "ON_TRACK");
        insertAlert(4002L, "WARNING", Instant.parse("2026-12-30T12:00:00Z"));

        insertDeadline(4003L, "MEDIUM", 480, 60,
                Instant.parse("2026-12-30T03:00:00Z"),
                Instant.parse("2026-12-30T10:00:00Z"),
                Instant.parse("2026-12-30T11:00:00Z"),
                Instant.parse("2026-12-30T11:00:00Z"),
                "RESOLVED_ON_TIME");

        insertDeadline(4004L, "MEDIUM", 480, 60,
                Instant.parse("2026-12-30T03:00:00Z"),
                Instant.parse("2026-12-30T10:00:00Z"),
                Instant.parse("2026-12-30T11:00:00Z"),
                Instant.parse("2026-12-30T11:10:00Z"),
                "RESOLVED_LATE");

        // Ticket 4005 has no SLA record; Ticket 4999 belongs to agent 99 (must be excluded).
        when(ticketAccessClient.getAssignedTicketsForCurrentAgent(anyString())).thenReturn(List.of(
                new AssignedTicketRef(4001L, "TKT-4001", "Breached", "IN_PROGRESS", 7L),
                new AssignedTicketRef(4002L, "TKT-4002", "Due soon", "IN_PROGRESS", 7L),
                new AssignedTicketRef(4003L, "TKT-4003", "On time", "RESOLVED", 7L),
                new AssignedTicketRef(4004L, "TKT-4004", "Late", "RESOLVED", 7L),
                new AssignedTicketRef(4005L, "TKT-4005", "No SLA", "ASSIGNED", 7L),
                new AssignedTicketRef(4999L, "TKT-4999", "Other agent", "IN_PROGRESS", 99L)
        ));

        mockMvc.perform(get("/api/sla/agents/me/tickets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + signedJwt(7L, "AGENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(5))
                .andExpect(jsonPath("$[0].ticketId").value(4001))
                .andExpect(jsonPath("$[0].status").value("BREACHED"))
                .andExpect(jsonPath("$[0].alerts[0].kind").value("BREACH"))
                .andExpect(jsonPath("$[1].ticketId").value(4002))
                .andExpect(jsonPath("$[1].status").value("DUE_SOON"))
                .andExpect(jsonPath("$[1].alerts[0].kind").value("WARNING"))
                .andExpect(jsonPath("$[2].ticketId").value(4003))
                .andExpect(jsonPath("$[2].status").value("RESOLVED_ON_TIME"))
                .andExpect(jsonPath("$[2].outcome").value("ON_TIME"))
                .andExpect(jsonPath("$[3].ticketId").value(4004))
                .andExpect(jsonPath("$[3].status").value("RESOLVED_LATE"))
                .andExpect(jsonPath("$[3].outcome").value("LATE"))
                .andExpect(jsonPath("$[4].ticketId").value(4005))
                .andExpect(jsonPath("$[4].status").value("SLA_UNAVAILABLE"));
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
                "{\"sub\":\"agent@example.com\",\"iss\":\"ticket-resolution-engine\",\"userId\":"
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
