package com.runtimerangers.ticketresolutionengine.service;

import com.runtimerangers.ticketresolutionengine.entity.User;
import com.runtimerangers.ticketresolutionengine.enums.AgentSkill;
import com.runtimerangers.ticketresolutionengine.enums.Role;
import com.runtimerangers.ticketresolutionengine.repository.AgentSkillMappingRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AgentSelectionService {
    private final AgentSkillMappingRepository skillMappingRepository;

    public AgentSelectionService(
            AgentSkillMappingRepository skillMappingRepository) {
        this.skillMappingRepository = skillMappingRepository;
    }

    @Transactional(readOnly = true)
    public List<User> findEligibleAgents(AgentSkill requiredSkill) {

        return skillMappingRepository
                .findBySkillAndAgent_RoleAndAgent_EnabledTrue(
                        requiredSkill,
                        Role.AGENT
                )
                .stream()
                .map(mapping -> mapping.getAgent())
                .toList();
    }
}
