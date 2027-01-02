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
        "spring.datasource.url=jdbc:h2:mem:agent_sla_alerts_test;MODE=MySQL;DB_CLOSE_DELAY=-1"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AgentSlaAlertIntegrationTest {

    private static final Instant FIXED_NOW = Instant.parse("2027-01-02T12:00:00Z");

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
    void enforcesAuthAndHandlesEmptyQueueSafely() throws Exception {
        mockMvc.perform(get("/api/sla/agents/me/alerts"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/sla/agents/me/alerts")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + signedJwt(2L, "USER")))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/sla/agents/me/alerts")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + signedJwt(1L, "ADMIN")))
                .andExpect(status().isForbidden());

        when(ticketAccessClient.getAssignedTicketsForCurrentAgent(anyString())).thenReturn(List.of());

        mockMvc.perform(get("/api/sla/agents/me/alerts")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + signedJwt(7L, "AGENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.totalPages").value(0))
                .andExpect(jsonPath("$.summary.warningCount").value(0))
                .andExpect(jsonPath("$.summary.breachCount").value(0))
                .andExpect(jsonPath("$.summary.totalActive").value(0));
    }

    @Test
    void filtersPaginatesIsolatesAgentsAndHandlesResolvedHistory() throws Exception {
        // 5001: Active BREACH (CRITICAL, dueAt 11:30)
        insertDeadline(5001L, "CRITICAL", 30, 10,
                Instant.parse("2027-01-02T11:00:00Z"),
                Instant.parse("2027-01-02T11:20:00Z"),
                Instant.parse("2027-01-02T11:30:00Z"),
                null, "ON_TRACK");
        insertAlert(5001L, "BREACH", Instant.parse("2027-01-02T11:30:00Z"));

        // 5002: Active WARNING at exact warnAt boundary (HIGH, warnAt == FIXED_NOW)
        insertDeadline(5002L, "HIGH", 120, 30,
                Instant.parse("2027-01-02T10:30:00Z"),
                Instant.parse("2027-01-02T12:00:00Z"),
                Instant.parse("2027-01-02T12:30:00Z"),
                null, "ON_TRACK");
        insertAlert(5002L, "WARNING", Instant.parse("2027-01-02T12:00:00Z"));

        // 5003: ON_TRACK (excluded from alerts)
        insertDeadline(5003L, "LOW", 1440, 120,
                Instant.parse("2027-01-02T11:00:00Z"),
                Instant.parse("2027-01-03T09:00:00Z"),
                Instant.parse("2027-01-03T11:00:00Z"),
                null, "ON_TRACK");

        // 5004: RESOLVED_LATE (excluded by default; included with active=false when includeResolved=true)
        insertDeadline(5004L, "HIGH", 120, 30,
                Instant.parse("2027-01-02T07:00:00Z"),
                Instant.parse("2027-01-02T08:30:00Z"),
                Instant.parse("2027-01-02T09:00:00Z"),
                Instant.parse("2027-01-02T09:20:00Z"), "RESOLVED_LATE");
        insertAlert(5004L, "BREACH", Instant.parse("2027-01-02T09:00:00Z"));

        // 5005: RESOLVED_ON_TIME (exact boundary, no breach)
        insertDeadline(5005L, "MEDIUM", 480, 60,
                Instant.parse("2027-01-02T03:00:00Z"),
                Instant.parse("2027-01-02T10:00:00Z"),
                Instant.parse("2027-01-02T11:00:00Z"),
                Instant.parse("2027-01-02T11:00:00Z"), "RESOLVED_ON_TIME");

        // 5006: Missing dueAt (must be excluded safely)
        insertDeadline(5006L, "HIGH", null, null, null, null, null, null, "PENDING_CREATION");

        // 5999: Belongs to another agent 99 (must NEVER leak in results or counts!)
        insertDeadline(5999L, "CRITICAL", 30, 10,
                Instant.parse("2027-01-02T10:00:00Z"),
                Instant.parse("2027-01-02T10:20:00Z"),
                Instant.parse("2027-01-02T10:30:00Z"),
                null, "ON_TRACK");
        insertAlert(5999L, "BREACH", Instant.parse("2027-01-02T10:30:00Z"));

        when(ticketAccessClient.getAssignedTicketsForCurrentAgent(anyString())).thenReturn(List.of(
                new AssignedTicketRef(5001L, "TKT-5001", "Gateway outage", "IN_PROGRESS", 7L),
                new AssignedTicketRef(5002L, "TKT-5002", "Gateway latency", "IN_PROGRESS", 7L),
                new AssignedTicketRef(5003L, "TKT-5003", "Normal request", "ASSIGNED", 7L),
                new AssignedTicketRef(5004L, "TKT-5004", "Late resolved", "RESOLVED", 7L),
                new AssignedTicketRef(5005L, "TKT-5005", "On time resolved", "RESOLVED", 7L),
                new AssignedTicketRef(5006L, "TKT-5006", "Pending deadline", "ASSIGNED", 7L),
                new AssignedTicketRef(5007L, "TKT-5007", "No SLA row", "ASSIGNED", 7L),
                new AssignedTicketRef(5999L, "TKT-5999", "Other agent breach", "IN_PROGRESS", 99L)
        ));

        String agentAuth = "Bearer " + signedJwt(7L, "AGENT");

        // 1. Default active alerts sorted dueAt ASC, ignoring spoofed agentId=99
        mockMvc.perform(get("/api/sla/agents/me/alerts")
                        .param("agentId", "99")
                        .header(HttpHeaders.AUTHORIZATION, agentAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.summary.warningCount").value(1))
                .andExpect(jsonPath("$.summary.breachCount").value(1))
                .andExpect(jsonPath("$.summary.totalActive").value(2))
                .andExpect(jsonPath("$.content[0].ticketId").value(5001))
                .andExpect(jsonPath("$.content[0].alertType").value("BREACH"))
                .andExpect(jsonPath("$.content[0].active").value(true))
                .andExpect(jsonPath("$.content[1].ticketId").value(5002))
                .andExpect(jsonPath("$.content[1].alertType").value("WARNING"))
                .andExpect(jsonPath("$.content[1].active").value(true));

        // 2. Final partial page (size=1, page=1)
        mockMvc.perform(get("/api/sla/agents/me/alerts")
                        .param("size", "1")
                        .param("page", "1")
                        .header(HttpHeaders.AUTHORIZATION, agentAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].ticketId").value(5002))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(2));

        // 3. Empty page beyond end
        mockMvc.perform(get("/api/sla/agents/me/alerts")
                        .param("size", "10")
                        .param("page", "5")
                        .header(HttpHeaders.AUTHORIZATION, agentAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.totalElements").value(2));

        // 4. Filter: WARNING only
        mockMvc.perform(get("/api/sla/agents/me/alerts")
                        .param("type", "WARNING")
                        .header(HttpHeaders.AUTHORIZATION, agentAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].ticketId").value(5002));

        // 5. Combined filter: BREACH + priority CRITICAL + search gateway
        mockMvc.perform(get("/api/sla/agents/me/alerts")
                        .param("type", "BREACH")
                        .param("priority", "CRITICAL")
                        .param("search", "gateway")
                        .header(HttpHeaders.AUTHORIZATION, agentAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].ticketId").value(5001));

        // 6. includeResolved=true preserves historical resolved-late breach with active=false
        mockMvc.perform(get("/api/sla/agents/me/alerts")
                        .param("includeResolved", "true")
                        .header(HttpHeaders.AUTHORIZATION, agentAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.summary.breachCount").value(2))
                .andExpect(jsonPath("$.summary.warningCount").value(1))
                .andExpect(jsonPath("$.summary.totalActive").value(2))
                .andExpect(jsonPath("$.content[0].ticketId").value(5004))
                .andExpect(jsonPath("$.content[0].active").value(false))
                .andExpect(jsonPath("$.content[0].outcome").value("LATE"));

        // 7. Invalid params -> 400
        mockMvc.perform(get("/api/sla/agents/me/alerts")
                        .param("size", "101")
                        .header(HttpHeaders.AUTHORIZATION, agentAuth))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/sla/agents/me/alerts")
                        .param("sortBy", "unknown")
                        .header(HttpHeaders.AUTHORIZATION, agentAuth))
                .andExpect(status().isBadRequest());
    }

    private void insertDeadline(
            long ticketId,
            String priority,
            Integer targetMinutes,
            Integer warningLeadMinutes,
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
                createdAt == null ? null : LocalDateTime.ofInstant(createdAt, ZoneOffset.UTC),
                warnAt == null ? null : LocalDateTime.ofInstant(warnAt, ZoneOffset.UTC),
                dueAt == null ? null : LocalDateTime.ofInstant(dueAt, ZoneOffset.UTC),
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
