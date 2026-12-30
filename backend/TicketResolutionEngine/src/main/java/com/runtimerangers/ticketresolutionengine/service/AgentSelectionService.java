package com.runtimerangers.ticketresolutionengine.service;

import com.runtimerangers.ticketresolutionengine.entity.AgentShift;
import com.runtimerangers.ticketresolutionengine.entity.User;
import com.runtimerangers.ticketresolutionengine.enums.AgentSkill;
import com.runtimerangers.ticketresolutionengine.enums.AssignmentFailureReason;
import com.runtimerangers.ticketresolutionengine.enums.Role;
import com.runtimerangers.ticketresolutionengine.enums.TicketStatus;
import com.runtimerangers.ticketresolutionengine.repository.AgentShiftRepository;
import com.runtimerangers.ticketresolutionengine.repository.AgentSkillMappingRepository;
import com.runtimerangers.ticketresolutionengine.repository.TicketRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;

import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class AgentSelectionService {
    private final AgentSkillMappingRepository skillMappingRepository;
    private final AgentShiftRepository shiftRepository;
    private final TicketRepository ticketRepository;

    public AgentSelectionService(
            AgentSkillMappingRepository skillMappingRepository,
            AgentShiftRepository shiftRepository,
            TicketRepository ticketRepository) {
        this.skillMappingRepository = skillMappingRepository;
        this.shiftRepository = shiftRepository;
        this.ticketRepository = ticketRepository;
    }

    @Transactional(readOnly = true)
    public AgentSelectionResult selectAgent(AgentSkill requiredSkill) {

        if (requiredSkill == null) {
            return new AgentSelectionResult(
                    null,
                    AssignmentFailureReason.CATEGORY_UNMAPPED
            );
        }

        List<User> skilledAgents = skillMappingRepository
                .findBySkillAndAgent_RoleAndAgent_EnabledTrue(
                        requiredSkill,
                        Role.AGENT
                )
                .stream()
                .map(mapping -> mapping.getAgent())
                .toList();

        if (skilledAgents.isEmpty()) {
            return new AgentSelectionResult(
                    null,
                    AssignmentFailureReason.NO_SKILL_MATCH
            );
        }

        List<Long> agentIds = skilledAgents.stream()
                .map(User::getId)
                .toList();

        Map<Long, AgentShift> shiftsByAgentId = shiftRepository
                .findByAgent_IdIn(agentIds)
                .stream()
                .collect(Collectors.toMap(
                        (AgentShift shift) -> shift.getAgent().getId(),
                        Function.identity()
                ));

        LocalTime ticketTime = LocalTime.now(ZoneOffset.UTC);

        List<User> agentsOnShift = skilledAgents.stream()
                .filter(agent -> {
                    AgentShift shift = shiftsByAgentId.get(agent.getId());

                    if (shift == null) {
                        return false;
                    }

                    LocalTime start = shift.getShiftStart();
                    LocalTime end = shift.getShiftEnd();

                    if (start.isBefore(end)) {
                        return !ticketTime.isBefore(start)
                                && ticketTime.isBefore(end);
                    }

                    return !ticketTime.isBefore(start)
                            || ticketTime.isBefore(end);
                })
                .toList();

        if (agentsOnShift.isEmpty()) {
            return new AgentSelectionResult(
                    null,
                    AssignmentFailureReason.NO_AGENT_ON_SHIFT
            );
        }

        List<TicketStatus> activeStatuses = List.of(
                TicketStatus.ASSIGNED,
                TicketStatus.IN_PROGRESS
        );

        List<User> availableAgents = agentsOnShift.stream()
                .filter(agent -> ticketRepository
                        .countByAssignedAgent_IdAndStatusIn(
                                agent.getId(),
                                activeStatuses
                        ) < agent.getMaxCapacity())
                .sorted((first, second) -> {
                    long firstWorkload = ticketRepository
                            .countByAssignedAgent_IdAndStatusIn(
                                    first.getId(), activeStatuses
                            );

                    long secondWorkload = ticketRepository
                            .countByAssignedAgent_IdAndStatusIn(
                                    second.getId(), activeStatuses
                            );

                    int comparison = Long.compare(
                            firstWorkload,
                            secondWorkload
                    );

                    if (comparison != 0) {
                        return comparison;
                    }

                    return Long.compare(first.getId(), second.getId());
                })
                .toList();

        if (availableAgents.isEmpty()) {
            return new AgentSelectionResult(
                    null,
                    AssignmentFailureReason.ALL_AGENTS_AT_CAPACITY
            );
        }

        return new AgentSelectionResult(
                availableAgents.get(0),
                null
        );
    }
}
