package com.runtimerangers.routing.service;

import com.runtimerangers.routing.client.TicketBackendClient;
import com.runtimerangers.routing.dto.request.AgentSkillsRequest;
import com.runtimerangers.routing.dto.response.AgentSkillsResponse;
import com.runtimerangers.routing.entity.Skill;
import com.runtimerangers.routing.exception.BadRequestException;
import com.runtimerangers.routing.exception.ResourceNotFoundException;
import com.runtimerangers.routing.repository.AgentSkillRepository;
import com.runtimerangers.routing.repository.SkillRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AgentRoutingConfigServiceSkillTest {

    @Mock
    private AgentSkillRepository agentSkillRepository;

    @Mock
    private SkillRepository skillRepository;

    @Mock
    private TicketBackendClient ticketBackendClient;

    @InjectMocks
    private AgentRoutingConfigService service;

    @Test
    void replaceAgentSkills_validatesAgentDeduplicatesAndReplaces() {
        Skill java = new Skill();
        java.setId(1L);
        java.setName("Java");
        java.setActive(true);

        Skill sql = new Skill();
        sql.setId(2L);
        sql.setName("MySQL");
        sql.setActive(true);

        when(skillRepository.findAllById(List.of(1L, 2L))).thenReturn(List.of(sql, java));

        AgentSkillsResponse response = service.replaceAgentSkills(7L, new AgentSkillsRequest(List.of(1L, 2L, 1L)));

        verify(ticketBackendClient).verifyAgent(7L);
        verify(agentSkillRepository).deleteAllByAgentId(7L);
        verify(agentSkillRepository).saveAll(anyList());
        assertEquals(7L, response.agentId());
        assertEquals(2, response.skills().size());
        assertEquals("Java", response.skills().get(0).name());
    }

    @Test
    void replaceAgentSkills_missingSkillOrNonAgent_throwsExpectedException() {
        doThrow(new ResourceNotFoundException("Agent not found or user does not have AGENT role: 99"))
                .when(ticketBackendClient).verifyAgent(99L);

        assertThrows(ResourceNotFoundException.class,
                () -> service.replaceAgentSkills(99L, new AgentSkillsRequest(List.of(1L))));

        when(skillRepository.findAllById(List.of(1L))).thenReturn(List.of());
        assertThrows(ResourceNotFoundException.class,
                () -> service.replaceAgentSkills(7L, new AgentSkillsRequest(List.of(1L))));

        Skill inactive = new Skill();
        inactive.setId(3L);
        inactive.setName("Deprecated");
        inactive.setActive(false);
        when(skillRepository.findAllById(List.of(3L))).thenReturn(List.of(inactive));
        assertThrows(BadRequestException.class,
                () -> service.replaceAgentSkills(7L, new AgentSkillsRequest(List.of(3L))));
    }
}
