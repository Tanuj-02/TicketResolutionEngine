package com.runtimerangers.routing.controller;

import com.runtimerangers.routing.config.JwtConfig;
import com.runtimerangers.routing.config.SecurityConfig;
import com.runtimerangers.routing.dto.response.CategorySkillResponse;
import com.runtimerangers.routing.exception.GlobalExceptionHandler;
import com.runtimerangers.routing.exception.ResourceNotFoundException;
import com.runtimerangers.routing.service.CategorySkillService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = CategorySkillController.class)
@Import({SecurityConfig.class, JwtConfig.class, GlobalExceptionHandler.class})
@ActiveProfiles("test")
class CategorySkillControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CategorySkillService categorySkillService;

    @Test
    void listAndReadAndSaveCategoryMapping_adminJwt_returns200() throws Exception {
        CategorySkillResponse mapped = new CategorySkillResponse(5L, 2L, "Networking", true);
        when(categorySkillService.listAll()).thenReturn(List.of(mapped));
        when(categorySkillService.getByCategoryId(5L)).thenReturn(mapped);
        when(categorySkillService.saveOrUpdate(eq(5L), any())).thenReturn(mapped);

        mockMvc.perform(get("/api/routing/categories")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].categoryId").value(5))
                .andExpect(jsonPath("$[0].skillName").value("Networking"));

        mockMvc.perform(get("/api/routing/categories/5/skill")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.skillId").value(2));

        mockMvc.perform(put("/api/routing/categories/5/skill")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skillId\": 2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.skillId").value(2));
    }

    @Test
    void saveMapping_invalidInputAndMissingSkill_returns400And404() throws Exception {
        mockMvc.perform(put("/api/routing/categories/5/skill")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.skillId").value("Skill ID is required"));

        when(categorySkillService.saveOrUpdate(eq(5L), any()))
                .thenThrow(new ResourceNotFoundException("Skill not found with id: 99"));

        mockMvc.perform(put("/api/routing/categories/5/skill")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skillId\": 99}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Skill not found with id: 99"));
    }
}
