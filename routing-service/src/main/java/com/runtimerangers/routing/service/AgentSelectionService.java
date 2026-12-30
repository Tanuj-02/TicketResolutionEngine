
package com.runtimerangers.routing.service;

import com.runtimerangers.routing.entity.AgentShift;
import com.runtimerangers.routing.entity.CategorySkill;
import com.runtimerangers.routing.entity.RoutingOutcome;
import com.runtimerangers.routing.event.RoutingDecided;
import com.runtimerangers.routing.event.TicketCreated;
import com.runtimerangers.routing.repository.AgentShiftRepository;
import com.runtimerangers.routing.repository.AgentSkillRepository;
import com.runtimerangers.routing.repository.CategorySkillRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AgentSelectionService implements AgentSelection {

    private final CategorySkillRepository categorySkillRepository;
    private final AgentSkillRepository agentSkillRepository;
    private final AgentShiftRepository agentShiftRepository;
    private final AgentWorkloadService agentWorkloadService;
    private final ServiceTokenProvider serviceTokenProvider;

    @Override
    public RoutingDecided select(TicketCreated ticket) {

        Instant now = Instant.now();

        CategorySkill categorySkill = categorySkillRepository
                .findById(ticket.categoryId())
                .orElse(null);

        if (categorySkill == null) {
            return new RoutingDecided(
                    ticket.eventId(),
                    ticket.ticketId(),
                    RoutingOutcome.CATEGORY_UNMAPPED,
                    null,
                    now
            );
        }

        List<Long> matchingAgentIds = agentSkillRepository
                .findBySkillId(categorySkill.getSkillId())
                .stream()
                .map(agentSkill -> agentSkill.getAgentId())
                .distinct()
                .toList();

        if (matchingAgentIds.isEmpty()) {
            return new RoutingDecided(
                    ticket.eventId(),
                    ticket.ticketId(),
                    RoutingOutcome.NO_SKILL_MATCH,
                    null,
                    now
            );
        }

        Set<Long> onShiftAgentIds = agentShiftRepository
                .findByAgentIdIn(matchingAgentIds)
                .stream()
                .filter(shift ->
                        !now.isBefore(shift.getStartsAt())
                                && now.isBefore(shift.getEndsAt()))
                .map(AgentShift::getAgentId)
                .collect(Collectors.toSet());

        if (onShiftAgentIds.isEmpty()) {
            return new RoutingDecided(
                    ticket.eventId(),
                    ticket.ticketId(),
                    RoutingOutcome.OFF_SHIFT,
                    null,
                    now
            );
        }

        var workloadRows = agentWorkloadService.getAgentWorkloads(
                serviceTokenProvider.getAuthorizationHeader()
        );

        var selectedAgent = workloadRows.stream()
                .filter(agent -> onShiftAgentIds.contains(agent.agentId()))
                .filter(agent -> agent.freeSlots() > 0)
                .min((first, second) -> {
                    int workloadComparison = Long.compare(
                            first.activeTickets(),
                            second.activeTickets()
                    );

                    if (workloadComparison != 0) {
                        return workloadComparison;
                    }

                    return Long.compare(
                            first.agentId(),
                            second.agentId()
                    );
                })
                .orElse(null);

        if (selectedAgent == null) {
            return new RoutingDecided(
                    ticket.eventId(),
                    ticket.ticketId(),
                    RoutingOutcome.AT_CAPACITY,
                    null,
                    now
            );
        }

        return new RoutingDecided(
                ticket.eventId(),
                ticket.ticketId(),
                RoutingOutcome.SELECTED,
                selectedAgent.agentId(),
                now
        );
    }
}
