package com.runtimerangers.routing.controller;

import com.runtimerangers.routing.config.JwtConfig;
import com.runtimerangers.routing.config.SecurityConfig;
import com.runtimerangers.routing.dto.response.*;
import com.runtimerangers.routing.exception.BadRequestException;
import com.runtimerangers.routing.exception.GlobalExceptionHandler;
import com.runtimerangers.routing.exception.ResourceNotFoundException;
import com.runtimerangers.routing.service.AgentRoutingConfigService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AgentRoutingConfigController.class)
@Import({SecurityConfig.class, JwtConfig.class, GlobalExceptionHandler.class})
@ActiveProfiles("test")
class AgentRoutingConfigControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AgentRoutingConfigService agentRoutingConfigService;

    @Test
    void replaceAgentSkills_validAdminJwt_returns200() throws Exception {
        when(agentRoutingConfigService.replaceAgentSkills(eq(7L), any()))
                .thenReturn(new AgentSkillsResponse(7L, List.of(
                        new SkillResponse(1L, "Java", "Backend", true),
                        new SkillResponse(2L, "Networking", null, true)
                )));

        mockMvc.perform(put("/api/routing/agents/7/skills")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "skillIds": [1, 2]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.agentId").value(7))
                .andExpect(jsonPath("$.skills.length()").value(2))
                .andExpect(jsonPath("$.skills[0].name").value("Java"));
    }

    @Test
    void replaceAgentSkills_emptyListToClear_returns200() throws Exception {
        when(agentRoutingConfigService.replaceAgentSkills(eq(7L), any()))
                .thenReturn(new AgentSkillsResponse(7L, List.of()));

        mockMvc.perform(put("/api/routing/agents/7/skills")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "skillIds": []
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.agentId").value(7))
                .andExpect(jsonPath("$.skills").isEmpty());
    }

    @Test
    void replaceAgentSkills_missingSkillOrAgent_returns404_andDisabledAgent_returns400() throws Exception {
        when(agentRoutingConfigService.replaceAgentSkills(eq(999L), any()))
                .thenThrow(new ResourceNotFoundException("Agent not found with id: 999"));
        when(agentRoutingConfigService.replaceAgentSkills(eq(8L), any()))
                .thenThrow(new BadRequestException("Agent account with id 8 is disabled"));

        mockMvc.perform(put("/api/routing/agents/999/skills")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "skillIds": [1]
                                }
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Agent not found with id: 999"));

        mockMvc.perform(put("/api/routing/agents/8/skills")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "skillIds": [1]
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Agent account with id 8 is disabled"));
    }

    @Test
    void getAgentSkills_adminJwt_returns200_andNonAdminReturns403_andUnauthenticatedReturns401() throws Exception {
        when(agentRoutingConfigService.getAgentSkills(7L))
                .thenReturn(new AgentSkillsResponse(7L, List.of(
                        new SkillResponse(1L, "Java", null, true)
                )));

        mockMvc.perform(get("/api/routing/agents/7/skills")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.agentId").value(7))
                .andExpect(jsonPath("$.skills[0].id").value(1));

        mockMvc.perform(get("/api/routing/agents/7/skills")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_AGENT"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").exists());

        mockMvc.perform(get("/api/routing/agents/7/skills"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void replaceAgentShifts_validUtcWindows_returns200() throws Exception {
        Instant start = Instant.parse("2026-12-28T09:00:00Z");
        Instant end = Instant.parse("2026-12-28T17:00:00Z");
        when(agentRoutingConfigService.replaceAgentShifts(eq(7L), any()))
                .thenReturn(new AgentShiftsResponse(7L, List.of(
                        new ShiftWindowResponse(10L, start, end)
                )));

        mockMvc.perform(put("/api/routing/agents/7/shift")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "shifts": [
                                    {
                                      "startsAt": "2026-12-28T09:00:00Z",
                                      "endsAt": "2026-12-28T17:00:00Z"
                                    }
                                  ]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.agentId").value(7))
                .andExpect(jsonPath("$.shifts[0].id").value(10))
                .andExpect(jsonPath("$.shifts[0].startsAt").value("2026-12-28T09:00:00Z"))
                .andExpect(jsonPath("$.shifts[0].endsAt").value("2026-12-28T17:00:00Z"));
    }

    @Test
    void replaceAgentShifts_invalidWindowOrMissingTimestamp_returns400() throws Exception {
        when(agentRoutingConfigService.replaceAgentShifts(eq(7L), any()))
                .thenThrow(new BadRequestException("Invalid shift: start time must be earlier than end time."));

        mockMvc.perform(put("/api/routing/agents/7/shift")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "shifts": [
                                    {
                                      "startsAt": "2026-12-28T17:00:00Z",
                                      "endsAt": "2026-12-28T09:00:00Z"
                                    }
                                  ]
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid shift: start time must be earlier than end time."));

        mockMvc.perform(put("/api/routing/agents/7/shift")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "shifts": [
                                    {
                                      "startsAt": "2026-12-28T09:00:00Z",
                                      "endsAt": null
                                    }
                                  ]
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors['shifts[0].endsAt']").value("Shift end time is required"));
    }

    @Test
    void saveOrUpdateCapacity_validZeroAndPositive_returns200_andNegativeOrMissing_returns400() throws Exception {
        when(agentRoutingConfigService.saveOrUpdateCapacity(eq(7L), any()))
                .thenReturn(new AgentCapacityResponse(7L, 0));

        mockMvc.perform(put("/api/routing/agents/7/capacity")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "maxActive": 0
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.agentId").value(7))
                .andExpect(jsonPath("$.maxActive").value(0));

        mockMvc.perform(put("/api/routing/agents/7/capacity")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "maxActive": -1
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.maxActive").value("Agent capacity cannot be negative."));

        mockMvc.perform(put("/api/routing/agents/7/capacity")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.maxActive").value("Maximum active tickets is required"));
    }

    @Test
    void getAndPutAgentConfiguration_returnsCompleteConfiguration_andRejectsInvalidAgentId() throws Exception {
        AgentRoutingConfigurationResponse response = new AgentRoutingConfigurationResponse(
                7L,
                List.of(1L),
                List.of(new SkillResponse(1L, "Java", "Backend", true)),
                List.of(new ShiftWindowResponse(
                        11L,
                        Instant.parse("2026-12-28T09:00:00Z"),
                        Instant.parse("2026-12-28T17:00:00Z")
                )),
                5,
                List.of(new CategorySkillResponse(3L, 1L, "Java", true))
        );

        when(agentRoutingConfigService.getAgentConfiguration(7L)).thenReturn(response);
        when(agentRoutingConfigService.updateAgentConfiguration(eq(7L), any())).thenReturn(response);

        mockMvc.perform(get("/api/routing/agents/7/configuration")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.agentId").value(7))
                .andExpect(jsonPath("$.skillIds[0]").value(1))
                .andExpect(jsonPath("$.skills[0].name").value("Java"))
                .andExpect(jsonPath("$.shifts[0].id").value(11))
                .andExpect(jsonPath("$.maxActive").value(5))
                .andExpect(jsonPath("$.categoryMappings[0].categoryId").value(3));

        mockMvc.perform(put("/api/routing/agents/7/configuration")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "skillIds": [1],
                                  "shifts": [
                                    {
                                      "startsAt": "2026-12-28T09:00:00Z",
                                      "endsAt": "2026-12-28T17:00:00Z"
                                    }
                                  ],
                                  "maxActive": 5
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.agentId").value(7))
                .andExpect(jsonPath("$.maxActive").value(5));

        mockMvc.perform(get("/api/routing/agents/0/configuration")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.agentId").value("Agent ID must be positive"));
    }
}
