package com.runtimerangers.routing.service;

import com.runtimerangers.routing.client.TicketBackendClient;
import com.runtimerangers.routing.dto.response.AgentRoutingConfigurationResponse;
import com.runtimerangers.routing.entity.AgentCapacity;
import com.runtimerangers.routing.entity.AgentShift;
import com.runtimerangers.routing.entity.AgentSkill;
import com.runtimerangers.routing.entity.CategorySkill;
import com.runtimerangers.routing.entity.Skill;
import com.runtimerangers.routing.exception.ResourceNotFoundException;
import com.runtimerangers.routing.repository.AgentCapacityRepository;
import com.runtimerangers.routing.repository.AgentShiftRepository;
import com.runtimerangers.routing.repository.AgentSkillRepository;
import com.runtimerangers.routing.repository.CategorySkillRepository;
import com.runtimerangers.routing.repository.SkillRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AgentRoutingConfigServiceConfigTest {

    @Mock
    private AgentSkillRepository agentSkillRepository;

    @Mock
    private AgentShiftRepository agentShiftRepository;

    @Mock
    private AgentCapacityRepository agentCapacityRepository;

    @Mock
    private CategorySkillRepository categorySkillRepository;

    @Mock
    private SkillRepository skillRepository;

    @Mock
    private TicketBackendClient ticketBackendClient;

    @InjectMocks
    private AgentRoutingConfigService service;

    @Test
    void getAgentConfiguration_handlesUnconfiguredAgentGracefullyWithoutNullPointers() {
        when(agentSkillRepository.findByAgentId(7L)).thenReturn(List.of());
        when(agentShiftRepository.findByAgentIdOrderByStartsAtAsc(7L)).thenReturn(List.of());
        when(agentCapacityRepository.findById(7L)).thenReturn(Optional.empty());

        AgentRoutingConfigurationResponse response = service.getAgentConfiguration(7L);

        verify(ticketBackendClient).verifyAgent(7L);
        assertEquals(7L, response.agentId());
        assertTrue(response.skillIds().isEmpty());
        assertTrue(response.skills().isEmpty());
        assertTrue(response.shifts().isEmpty());
        assertNull(response.maxActive());
        assertTrue(response.categoryMappings().isEmpty());
    }

    @Test
    void getAgentConfiguration_returnsCombinedSkillsShiftsCapacityAndCategoryMappings() {
        AgentSkill as = new AgentSkill();
        as.setAgentId(7L);
        as.setSkillId(1L);

        Skill skill = new Skill();
        skill.setId(1L);
        skill.setName("Java");
        skill.setActive(true);

        AgentShift shift = new AgentShift();
        shift.setId(10L);
        shift.setAgentId(7L);
        shift.setStartsAt(Instant.parse("2026-12-27T09:00:00Z"));
        shift.setEndsAt(Instant.parse("2026-12-27T17:00:00Z"));

        AgentCapacity cap = new AgentCapacity();
        cap.setAgentId(7L);
        cap.setMaxActive(8);

        CategorySkill cs = new CategorySkill();
        cs.setCategoryId(5L);
        cs.setSkillId(1L);

        when(agentSkillRepository.findByAgentId(7L)).thenReturn(List.of(as));
        when(skillRepository.findAllById(List.of(1L))).thenReturn(List.of(skill));
        when(agentShiftRepository.findByAgentIdOrderByStartsAtAsc(7L)).thenReturn(List.of(shift));
        when(agentCapacityRepository.findById(7L)).thenReturn(Optional.of(cap));
        when(categorySkillRepository.findAll()).thenReturn(List.of(cs));

        AgentRoutingConfigurationResponse response = service.getAgentConfiguration(7L);

        assertEquals(List.of(1L), response.skillIds());
        assertEquals(1, response.skills().size());
        assertEquals(1, response.shifts().size());
        assertEquals(8, response.maxActive());
        assertEquals(1, response.categoryMappings().size());
        assertEquals(5L, response.categoryMappings().get(0).categoryId());
    }

    @Test
    void getAgentConfiguration_missingAgent_throwsResourceNotFound() {
        doThrow(new ResourceNotFoundException("Agent not found: 404"))
                .when(ticketBackendClient).verifyAgent(404L);

        assertThrows(ResourceNotFoundException.class, () -> service.getAgentConfiguration(404L));
    }
}
