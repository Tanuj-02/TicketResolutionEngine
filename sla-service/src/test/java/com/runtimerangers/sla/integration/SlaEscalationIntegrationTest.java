package com.runtimerangers.sla.integration;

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
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Base64;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SlaEscalationIntegrationTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-27T12:20:00Z");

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

    @Value("${jwt.secret}")
    private String jwtSecret;

    @BeforeEach
    void resetDatabase() {
        jdbcTemplate.update("DELETE FROM sla_alerts");
        jdbcTemplate.update("DELETE FROM ticket_deadlines");
    }

    @Test
    void getEscalations_enforcesAdminAccessOnFullStack() throws Exception {
        mockMvc.perform(get("/api/sla/escalations"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/sla/escalations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + signedJwt(2L, "USER")))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/sla/escalations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + signedJwt(3L, "AGENT")))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/sla/escalations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + signedJwt(1L, "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.totalPages").value(0))
                .andExpect(jsonPath("$.summary.activeBreaches").value(0))
                .andExpect(jsonPath("$.summary.resolvedLateTickets").value(0));
    }

    @Test
    void getEscalations_separatesActiveAndResolvedLate_excludesOnTime_sortsOldestFirst_filtersAndPaginates() throws Exception {
        // Active unresolved breaches (oldest deadline first; tie on due_at broken by ticket_id ASC)
        insertDeadline(1042L, "CRITICAL", Instant.parse("2026-12-27T08:00:00Z"), null); // 260m overdue
        insertDeadline(1038L, "HIGH", Instant.parse("2026-12-27T10:10:00Z"), null);     // 130m overdue
        insertDeadline(1039L, "HIGH", Instant.parse("2026-12-27T10:10:00Z"), null);     // 130m overdue (tie -> secondary sort ticketId)

        // Resolved late (included in RESOLVED_LATE, excluded from ACTIVE)
        insertDeadline(1025L, "MEDIUM", Instant.parse("2026-12-27T07:00:00Z"), Instant.parse("2026-12-27T07:45:00Z")); // 45m overdue
        insertDeadline(1026L, "HIGH", Instant.parse("2026-12-27T09:00:00Z"), Instant.parse("2026-12-27T09:20:00Z"));   // 20m overdue

        // Resolved on time (at exact boundary and earlier) -> excluded everywhere
        insertDeadline(1050L, "HIGH", Instant.parse("2026-12-27T11:00:00Z"), Instant.parse("2026-12-27T11:00:00Z"));
        insertDeadline(1051L, "CRITICAL", Instant.parse("2026-12-27T11:00:00Z"), Instant.parse("2026-12-27T10:40:00Z"));

        // Unresolved but not yet due -> excluded everywhere
        insertDeadline(1060L, "CRITICAL", Instant.parse("2026-12-27T12:25:00Z"), null);

        String adminAuth = "Bearer " + signedJwt(1L, "ADMIN");

        // 1. Default queue: active unresolved first sorted by dueAt ASC, ticketId ASC; accurate DB summary
        mockMvc.perform(get("/api/sla/escalations")
                        .param("page", "0")
                        .param("size", "2")
                        .header(HttpHeaders.AUTHORIZATION, adminAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.summary.activeBreaches").value(3))
                .andExpect(jsonPath("$.summary.resolvedLateTickets").value(2))
                .andExpect(jsonPath("$.content[0].ticketId").value(1042))
                .andExpect(jsonPath("$.content[0].ticketReference").value("TKT-1042"))
                .andExpect(jsonPath("$.content[0].status").value("ACTIVE"))
                .andExpect(jsonPath("$.content[0].overdueDurationMinutes").value(260))
                .andExpect(jsonPath("$.content[1].ticketId").value(1038))
                .andExpect(jsonPath("$.content[1].status").value("ACTIVE"))
                .andExpect(jsonPath("$.content[1].overdueDurationMinutes").value(130));

        // 2. status=ACTIVE returns only active unresolved breaches (no RESOLVED_LATE, no on-time)
        mockMvc.perform(get("/api/sla/escalations")
                        .param("status", "ACTIVE")
                        .header(HttpHeaders.AUTHORIZATION, adminAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content.length()").value(3))
                .andExpect(jsonPath("$.content[0].ticketId").value(1042))
                .andExpect(jsonPath("$.content[1].ticketId").value(1038))
                .andExpect(jsonPath("$.content[2].ticketId").value(1039));

        // 3. status=RESOLVED_LATE returns only resolved-late history (no ACTIVE, no on-time)
        mockMvc.perform(get("/api/sla/escalations")
                        .param("status", "RESOLVED_LATE")
                        .header(HttpHeaders.AUTHORIZATION, adminAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].ticketId").value(1025))
                .andExpect(jsonPath("$.content[0].status").value("RESOLVED_LATE"))
                .andExpect(jsonPath("$.content[0].overdueDurationMinutes").value(45))
                .andExpect(jsonPath("$.content[1].ticketId").value(1026))
                .andExpect(jsonPath("$.content[1].overdueDurationMinutes").value(20));

        // 4. Priority-only filter (HIGH -> 2 ACTIVE + 1 RESOLVED_LATE)
        mockMvc.perform(get("/api/sla/escalations")
                        .param("priority", "HIGH")
                        .header(HttpHeaders.AUTHORIZATION, adminAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.summary.activeBreaches").value(2))
                .andExpect(jsonPath("$.summary.resolvedLateTickets").value(1));

        // 5. Combined priority + status filter (HIGH + ACTIVE -> 2 active records, pagination resets cleanly)
        mockMvc.perform(get("/api/sla/escalations")
                        .param("priority", "HIGH")
                        .param("status", "ACTIVE")
                        .header(HttpHeaders.AUTHORIZATION, adminAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].ticketId").value(1038))
                .andExpect(jsonPath("$.content[1].ticketId").value(1039));

        // 6. Invalid filter values return 400 with clean message (no stack trace)
        mockMvc.perform(get("/api/sla/escalations")
                        .param("priority", "UNKNOWN")
                        .header(HttpHeaders.AUTHORIZATION, adminAuth))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Unsupported priority filter 'UNKNOWN'. Expected one of: LOW, MEDIUM, HIGH, CRITICAL."));

        mockMvc.perform(get("/api/sla/escalations")
                        .param("status", "OPEN")
                        .header(HttpHeaders.AUTHORIZATION, adminAuth))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Unsupported status filter 'OPEN'. Expected one of: ACTIVE, RESOLVED_LATE."));
    }

    private void insertDeadline(long ticketId, String priority, Instant dueAt, Instant resolvedAt) {
        Instant createdAt = dueAt.minusSeconds(1800);
        Instant warnAt = dueAt.minusSeconds(600);
        jdbcTemplate.update("""
                INSERT INTO ticket_deadlines(ticket_id, priority, created_at, warn_at, due_at, resolved_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """,
                ticketId,
                priority,
                LocalDateTime.ofInstant(createdAt, ZoneOffset.UTC),
                LocalDateTime.ofInstant(warnAt, ZoneOffset.UTC),
                LocalDateTime.ofInstant(dueAt, ZoneOffset.UTC),
                resolvedAt == null ? null : LocalDateTime.ofInstant(resolvedAt, ZoneOffset.UTC)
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
