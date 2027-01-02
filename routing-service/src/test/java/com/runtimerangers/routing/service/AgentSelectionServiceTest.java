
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

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AgentSelectionServiceTest {

    @Mock
    private Clock clock;

    @Mock
    private CategorySkillRepository categorySkillRepository;

    @Mock
    private AgentSkillRepository agentSkillRepository;

    @Mock
    private AgentShiftRepository agentShiftRepository;

    @Mock
    private AgentWorkloadService agentWorkloadService;

    @InjectMocks
    private AgentSelectionService agentSelectionService;

    private TicketCreated ticket;

    @BeforeEach
    void setUp() {
        when(clock.instant()).thenReturn(
                Instant.parse("2026-12-31T10:00:00Z")
        );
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
                agentWorkloadService);
    }

    @Test
    void shouldReturnNoSkillMatchWhenNoAgentHasRequiredSkill() {
        mockCategorySkill();
        when(agentSkillRepository.findBySkillId(50L))
                .thenReturn(List.of());

        RoutingDecided result = agentSelectionService.select(ticket);

        assertEquals(RoutingOutcome.NO_SKILL_MATCH, result.outcome());
        assertNull(result.selectedAgentId());
        verifyNoInteractions(agentShiftRepository, agentWorkloadService);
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
        verifyNoInteractions(agentWorkloadService);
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
                        1L, "Agent One", 5, 5, 0, false
                )
        ));

        RoutingDecided result = agentSelectionService.select(ticket);

        assertEquals(RoutingOutcome.AT_CAPACITY, result.outcome());
        assertNull(result.selectedAgentId());
        assertNull(result.selectedCapacity());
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
                        3L, "Agent Three", 2, 5, 3, true
                ),
                new AgentCapacityWorkloadResponse(
                        2L, "Agent Two", 1, 5, 4, true
                ),
                new AgentCapacityWorkloadResponse(
                        1L, "Agent One", 1, 5, 4, true
                )
        ));

        RoutingDecided result = agentSelectionService.select(ticket);

        assertEquals(RoutingOutcome.SELECTED, result.outcome());
        assertEquals(1L, result.selectedAgentId());
        assertEquals(5, result.selectedCapacity());
    }
    @Test
    void shouldConsiderAgentOnShiftAtExactStartTime() {
        when(clock.instant()).thenReturn(
                Instant.parse("2026-12-31T09:00:00Z")
        );

        mockCategorySkill();
        when(agentSkillRepository.findBySkillId(50L))
                .thenReturn(List.of(agentSkill(1L)));
        when(agentShiftRepository.findByAgentIdIn(List.of(1L)))
                .thenReturn(List.of(activeShift(1L)));

        mockWorkloads(List.of(
                new AgentCapacityWorkloadResponse(1L, "Agent One", 1, 5, 4, true)
        ));

        RoutingDecided result = agentSelectionService.select(ticket);

        assertEquals(RoutingOutcome.SELECTED, result.outcome());
        assertEquals(1L, result.selectedAgentId());
    }
    @Test
    void shouldReturnOffShiftBeforeShiftStart() {
        when(clock.instant()).thenReturn(
                Instant.parse("2026-12-31T08:59:59Z")
        );

        mockCategorySkill();
        when(agentSkillRepository.findBySkillId(50L))
                .thenReturn(List.of(agentSkill(1L)));
        when(agentShiftRepository.findByAgentIdIn(List.of(1L)))
                .thenReturn(List.of(activeShift(1L)));

        RoutingDecided result = agentSelectionService.select(ticket);

        assertEquals(RoutingOutcome.OFF_SHIFT, result.outcome());
        assertNull(result.selectedAgentId());
        verifyNoInteractions(agentWorkloadService);
    }
    @Test
    void shouldConsiderAgentOnShiftJustBeforeEndTime() {
        when(clock.instant()).thenReturn(
                Instant.parse("2026-12-31T16:59:59Z")
        );

        mockCategorySkill();
        when(agentSkillRepository.findBySkillId(50L))
                .thenReturn(List.of(agentSkill(1L)));
        when(agentShiftRepository.findByAgentIdIn(List.of(1L)))
                .thenReturn(List.of(activeShift(1L)));

        mockWorkloads(List.of(
                new AgentCapacityWorkloadResponse(1L, "Agent One", 1, 5, 4, true)
        ));

        RoutingDecided result = agentSelectionService.select(ticket);

        assertEquals(RoutingOutcome.SELECTED, result.outcome());
        assertEquals(1L, result.selectedAgentId());
    }
    @Test
    void shouldReturnOffShiftAtExactEndTime() {
        when(clock.instant()).thenReturn(
                Instant.parse("2026-12-31T17:00:00Z")
        );

        mockCategorySkill();
        when(agentSkillRepository.findBySkillId(50L))
                .thenReturn(List.of(agentSkill(1L)));
        when(agentShiftRepository.findByAgentIdIn(List.of(1L)))
                .thenReturn(List.of(activeShift(1L)));

        RoutingDecided result = agentSelectionService.select(ticket);

        assertEquals(RoutingOutcome.OFF_SHIFT, result.outcome());
        assertNull(result.selectedAgentId());
        verifyNoInteractions(agentWorkloadService);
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

    private AgentShift shift(Long agentId, Instant start, Instant end) {
        AgentShift shift = new AgentShift();
        shift.setAgentId(agentId);
        shift.setStartsAt(start);
        shift.setEndsAt(end);
        return shift;
    }

    private AgentShift activeShift(Long agentId) {
        return shift(
                agentId,
                Instant.parse("2026-12-31T09:00:00Z"),
                Instant.parse("2026-12-31T17:00:00Z")
        );
    }

    private void mockWorkloads(List<AgentCapacityWorkloadResponse> workloads) {
        when(agentWorkloadService.getAgentWorkloads())
                .thenReturn(workloads);
    }
}
