package com.runtimerangers.routing.service;

import com.runtimerangers.routing.client.TicketBackendClient;
import com.runtimerangers.routing.dto.request.AgentCapacityRequest;
import com.runtimerangers.routing.dto.response.AgentCapacityResponse;
import com.runtimerangers.routing.entity.AgentCapacity;
import com.runtimerangers.routing.exception.BadRequestException;
import com.runtimerangers.routing.repository.AgentCapacityRepository;
import com.runtimerangers.routing.repository.AgentShiftRepository;
import com.runtimerangers.routing.repository.AgentSkillRepository;
import com.runtimerangers.routing.repository.SkillRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AgentRoutingConfigServiceCapacityTest {

    @Mock
    private AgentSkillRepository agentSkillRepository;

    @Mock
    private AgentShiftRepository agentShiftRepository;

    @Mock
    private AgentCapacityRepository agentCapacityRepository;

    @Mock
    private SkillRepository skillRepository;

    @Mock
    private TicketBackendClient ticketBackendClient;

    @InjectMocks
    private AgentRoutingConfigService service;

    @Test
    void saveOrUpdateCapacity_acceptsZeroAndPositiveValues() {
        when(agentCapacityRepository.findById(7L)).thenReturn(Optional.empty());
        when(agentCapacityRepository.save(any(AgentCapacity.class))).thenAnswer(inv -> inv.getArgument(0));

        AgentCapacityResponse zeroResponse = service.saveOrUpdateCapacity(7L, new AgentCapacityRequest(0));
        assertEquals(7L, zeroResponse.agentId());
        assertEquals(0, zeroResponse.maxActive());

        AgentCapacity existing = new AgentCapacity();
        existing.setAgentId(7L);
        existing.setMaxActive(0);
        when(agentCapacityRepository.findById(7L)).thenReturn(Optional.of(existing));

        AgentCapacityResponse updatedResponse = service.saveOrUpdateCapacity(7L, new AgentCapacityRequest(10));
        assertEquals(10, updatedResponse.maxActive());
        verify(ticketBackendClient, times(2)).verifyAgent(7L);
    }

    @Test
    void saveOrUpdateCapacity_negativeValue_throwsBadRequest() {
        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> service.saveOrUpdateCapacity(7L, new AgentCapacityRequest(-1)));
        assertEquals("Agent capacity cannot be negative.", ex.getMessage());
        verify(agentCapacityRepository, never()).save(any());
    }
}
