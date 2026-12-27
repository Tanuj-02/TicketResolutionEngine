package com.runtimerangers.sla.controller;

import com.runtimerangers.sla.config.JwtConfig;
import com.runtimerangers.sla.config.SecurityConfig;
import com.runtimerangers.sla.dto.response.EscalationStatus;
import com.runtimerangers.sla.dto.response.SlaEscalationItemResponse;
import com.runtimerangers.sla.dto.response.SlaEscalationPageResponse;
import com.runtimerangers.sla.dto.response.SlaEscalationSummaryResponse;
import com.runtimerangers.sla.exception.GlobalExceptionHandler;
import com.runtimerangers.sla.service.SlaEscalationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.List;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = SlaEscalationController.class)
@Import({SecurityConfig.class, JwtConfig.class, GlobalExceptionHandler.class})
@ActiveProfiles("test")
class SlaEscalationSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SlaEscalationService slaEscalationService;

    @Value("${jwt.secret}")
    private String jwtSecret;

    @Test
    void getEscalations_adminJwt_returns200() throws Exception {
        when(slaEscalationService.getEscalations(0, 10, null, null))
                .thenReturn(new SlaEscalationPageResponse(
                        List.of(new SlaEscalationItemResponse(
                                1042L,
                                "TKT-1042",
                                "CRITICAL",
                                EscalationStatus.ACTIVE,
                                Instant.parse("2026-12-27T08:00:00Z"),
                                null,
                                260L
                        )),
                        0,
                        10,
                        1,
                        1,
                        new SlaEscalationSummaryResponse(1, 0)
                ));

        mockMvc.perform(get("/api/sla/escalations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + signedJwt(1L, "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].ticketReference").value("TKT-1042"))
                .andExpect(jsonPath("$.content[0].status").value("ACTIVE"));
    }

    @Test
    void getEscalations_userJwt_returns403() throws Exception {
        mockMvc.perform(get("/api/sla/escalations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + signedJwt(2L, "USER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("You do not have permission to perform this action."));

        verifyNoInteractions(slaEscalationService);
    }

    @Test
    void getEscalations_agentJwt_returns403() throws Exception {
        mockMvc.perform(get("/api/sla/escalations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + signedJwt(3L, "AGENT")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("You do not have permission to perform this action."));

        verifyNoInteractions(slaEscalationService);
    }

    @Test
    void getEscalations_unauthenticatedOrMalformedJwt_returns401() throws Exception {
        mockMvc.perform(get("/api/sla/escalations"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Authentication is required or the JWT is invalid."));

        mockMvc.perform(get("/api/sla/escalations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer invalid.jwt.token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Authentication is required or the JWT is invalid."));

        verifyNoInteractions(slaEscalationService);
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
