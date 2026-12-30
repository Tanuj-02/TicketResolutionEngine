
package com.runtimerangers.routing.service;

import com.runtimerangers.routing.dto.AgentCapacityWorkloadResponse;
import com.runtimerangers.routing.entity.AgentShift;
import com.runtimerangers.routing.entity.AgentSkill;
import com.runtimerangers.routing.entity.CategorySkill;
import com.runtimerangers.routing.entity.RoutingOutcome;
import com.runtimerangers.routing.event.RoutingDecided;
import com.runtimerangers.routing.event.TicketCreated;
import com.runtimerangers.routing.repository.AgentShiftRepository;
import com.runtimerangers.routing.repository.AgentSkillRepository;
import com.runtimerangers.routing.repository.CategorySkillRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AgentSelectionServiceTest {

    @Mock
    private CategorySkillRepository categorySkillRepository;

    @Mock
    private AgentSkillRepository agentSkillRepository;

    @Mock
    private AgentShiftRepository agentShiftRepository;

    @Mock
    private AgentWorkloadService agentWorkloadService;

    @Mock
    private ServiceTokenProvider serviceTokenProvider;

    @InjectMocks
    private AgentSelectionService agentSelectionService;

    private TicketCreated ticket;

    @BeforeEach
    void setUp() {
        ticket = new TicketCreated(
                UUID.randomUUID(),
                100L,
                10L,
                "HIGH",
                Instant.now()
        );
    }

    @Test
    void shouldReturnCategoryUnmappedWhenCategoryHasNoSkillMapping() {
        when(categorySkillRepository.findById(10L))
                .thenReturn(Optional.empty());

        RoutingDecided result = agentSelectionService.select(ticket);

        assertEquals(RoutingOutcome.CATEGORY_UNMAPPED, result.outcome());
        assertNull(result.selectedAgentId());
        verifyNoInteractions(agentSkillRepository, agentShiftRepository,
                agentWorkloadService, serviceTokenProvider);
    }

    @Test
    void shouldReturnNoSkillMatchWhenNoAgentHasRequiredSkill() {
        mockCategorySkill();
        when(agentSkillRepository.findBySkillId(50L))
                .thenReturn(List.of());

        RoutingDecided result = agentSelectionService.select(ticket);

        assertEquals(RoutingOutcome.NO_SKILL_MATCH, result.outcome());
        assertNull(result.selectedAgentId());
        verifyNoInteractions(agentShiftRepository, agentWorkloadService,
                serviceTokenProvider);
    }

    @Test
    void shouldReturnOffShiftWhenNoMatchingAgentIsOnShift() {
        mockCategorySkill();
        when(agentSkillRepository.findBySkillId(50L))
                .thenReturn(List.of(agentSkill(1L)));

        when(agentShiftRepository.findByAgentIdIn(List.of(1L)))
                .thenReturn(List.of());

        RoutingDecided result = agentSelectionService.select(ticket);

        assertEquals(RoutingOutcome.OFF_SHIFT, result.outcome());
        assertNull(result.selectedAgentId());
        verifyNoInteractions(agentWorkloadService, serviceTokenProvider);
    }

    @Test
    void shouldReturnAtCapacityWhenAllOnShiftAgentsAreFull() {
        mockCategorySkill();

        when(agentSkillRepository.findBySkillId(50L))
                .thenReturn(List.of(agentSkill(1L)));

        when(agentShiftRepository.findByAgentIdIn(List.of(1L)))
                .thenReturn(List.of(activeShift(1L)));

        mockWorkloads(List.of(
                new AgentCapacityWorkloadResponse(
                        1L, "Agent One", 5, 5, 0
                )
        ));

        RoutingDecided result = agentSelectionService.select(ticket);

        assertEquals(RoutingOutcome.AT_CAPACITY, result.outcome());
        assertNull(result.selectedAgentId());
    }

    @Test
    void shouldSelectLowestWorkloadAndUseLowestAgentIdAsTieBreaker() {
        mockCategorySkill();

        when(agentSkillRepository.findBySkillId(50L))
                .thenReturn(List.of(
                        agentSkill(3L),
                        agentSkill(2L),
                        agentSkill(1L)
                ));

        when(agentShiftRepository.findByAgentIdIn(List.of(3L, 2L, 1L)))
                .thenReturn(List.of(
                        activeShift(3L),
                        activeShift(2L),
                        activeShift(1L)
                ));

        mockWorkloads(List.of(
                new AgentCapacityWorkloadResponse(
                        3L, "Agent Three", 2, 5, 3
                ),
                new AgentCapacityWorkloadResponse(
                        2L, "Agent Two", 1, 5, 4
                ),
                new AgentCapacityWorkloadResponse(
                        1L, "Agent One", 1, 5, 4
                )
        ));

        RoutingDecided result = agentSelectionService.select(ticket);

        assertEquals(RoutingOutcome.SELECTED, result.outcome());
        assertEquals(1L, result.selectedAgentId());
    }

    private void mockCategorySkill() {
        CategorySkill categorySkill = new CategorySkill();
        categorySkill.setSkillId(50L);

        when(categorySkillRepository.findById(10L))
                .thenReturn(Optional.of(categorySkill));
    }

    private AgentSkill agentSkill(Long agentId) {
        AgentSkill skill = new AgentSkill();
        skill.setAgentId(agentId);
        skill.setSkillId(50L);
        return skill;
    }

    private AgentShift activeShift(Long agentId) {
        Instant now = Instant.now();

        AgentShift shift = new AgentShift();
        shift.setAgentId(agentId);
        shift.setStartsAt(now.minusSeconds(3600));
        shift.setEndsAt(now.plusSeconds(3600));

        return shift;
    }

    private void mockWorkloads(List<AgentCapacityWorkloadResponse> workloads) {
        when(serviceTokenProvider.getAuthorizationHeader())
                .thenReturn("Bearer test-token");

        when(agentWorkloadService.getAgentWorkloads("Bearer test-token"))
                .thenReturn(workloads);
    }
}

