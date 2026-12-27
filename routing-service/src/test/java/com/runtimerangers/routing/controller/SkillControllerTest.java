package com.runtimerangers.routing.controller;

import com.runtimerangers.routing.config.JwtConfig;
import com.runtimerangers.routing.config.SecurityConfig;
import com.runtimerangers.routing.dto.response.SkillResponse;
import com.runtimerangers.routing.exception.ConflictException;
import com.runtimerangers.routing.exception.GlobalExceptionHandler;
import com.runtimerangers.routing.exception.ResourceNotFoundException;
import com.runtimerangers.routing.service.SkillService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = SkillController.class)
@Import({SecurityConfig.class, JwtConfig.class, GlobalExceptionHandler.class})
@ActiveProfiles("test")
class SkillControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SkillService skillService;

    @Test
    void createSkill_adminJwt_returns201() throws Exception {
        when(skillService.create(any())).thenReturn(
                new SkillResponse(1L, "Java", "Backend services", true)
        );

        mockMvc.perform(post("/api/routing/skills")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Java",
                                  "description": "Backend services",
                                  "active": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Java"))
                .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    void createSkill_blankName_returns400WithFieldErrors() throws Exception {
        mockMvc.perform(post("/api/routing/skills")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "   ",
                                  "active": true
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name").value("Skill name is required"));
    }

    @Test
    void createSkill_duplicateName_returns409() throws Exception {
        when(skillService.create(any())).thenThrow(new ConflictException("Skill 'Java' already exists"));

        mockMvc.perform(post("/api/routing/skills")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Java"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Skill 'Java' already exists"));
    }

    @Test
    void listSkills_returns200_andNonAdminReturns403_andUnauthenticatedReturns401() throws Exception {
        when(skillService.list(null)).thenReturn(List.of(
                new SkillResponse(1L, "Java", "Backend", true),
                new SkillResponse(2L, "Networking", null, true)
        ));

        mockMvc.perform(get("/api/routing/skills")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Java"))
                .andExpect(jsonPath("$[1].name").value("Networking"));

        mockMvc.perform(get("/api/routing/skills")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_AGENT"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("You do not have permission to perform this action"));

        mockMvc.perform(get("/api/routing/skills"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Authentication is required or the JWT is invalid."));
    }

    @Test
    void updateSkill_missingSkill_returns404() throws Exception {
        when(skillService.update(eq(99L), any())).thenThrow(new ResourceNotFoundException("Skill not found with id: 99"));

        mockMvc.perform(put("/api/routing/skills/99")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Kubernetes",
                                  "active": false
                                }
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Skill not found with id: 99"));
    }
}
