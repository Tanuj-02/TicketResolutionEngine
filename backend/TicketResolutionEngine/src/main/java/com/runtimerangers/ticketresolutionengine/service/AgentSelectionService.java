package com.runtimerangers.ticketresolutionengine.service;

import com.runtimerangers.ticketresolutionengine.entity.AgentShift;
import com.runtimerangers.ticketresolutionengine.entity.User;
import com.runtimerangers.ticketresolutionengine.enums.AgentSkill;
import com.runtimerangers.ticketresolutionengine.enums.Role;
import com.runtimerangers.ticketresolutionengine.repository.AgentShiftRepository;
import com.runtimerangers.ticketresolutionengine.repository.AgentSkillMappingRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;

import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class AgentSelectionService {
    private final AgentSkillMappingRepository skillMappingRepository;
    private final AgentShiftRepository shiftRepository;
    public AgentSelectionService(
            AgentSkillMappingRepository skillMappingRepository,AgentShiftRepository shiftRepository) {
        this.skillMappingRepository = skillMappingRepository;
        this.shiftRepository = shiftRepository;
    }

    @Transactional(readOnly = true)
    public List<User> findEligibleAgents(AgentSkill requiredSkill) {

        List<User> skilledAgents = skillMappingRepository
                .findBySkillAndAgent_RoleAndAgent_EnabledTrue(
                        requiredSkill,
                        Role.AGENT
                )
                .stream()
                .map(AgentSkillMapping -> AgentSkillMapping.getAgent())
                .toList();

        if (skilledAgents.isEmpty()) {
            return List.of();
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

        LocalTime ticketTime = LocalTime.now();

        return skilledAgents.stream()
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
    }
}
