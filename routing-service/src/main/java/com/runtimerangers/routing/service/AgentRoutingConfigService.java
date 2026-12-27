package com.runtimerangers.routing.service;

import com.runtimerangers.routing.client.TicketBackendClient;
import com.runtimerangers.routing.dto.request.AgentSkillsRequest;
import com.runtimerangers.routing.dto.response.AgentSkillsResponse;
import com.runtimerangers.routing.dto.response.SkillResponse;
import com.runtimerangers.routing.entity.AgentSkill;
import com.runtimerangers.routing.entity.Skill;
import com.runtimerangers.routing.exception.BadRequestException;
import com.runtimerangers.routing.exception.ResourceNotFoundException;
import com.runtimerangers.routing.repository.AgentSkillRepository;
import com.runtimerangers.routing.repository.SkillRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AgentRoutingConfigService {

    private final AgentSkillRepository agentSkillRepository;
    private final SkillRepository skillRepository;
    private final TicketBackendClient ticketBackendClient;

    @Transactional
    public AgentSkillsResponse replaceAgentSkills(Long agentId, AgentSkillsRequest request) {
        ticketBackendClient.verifyAgent(agentId);

        List<Long> uniqueSkillIds = request.skillIds().stream().distinct().toList();
        List<Skill> validatedSkills = loadAndValidateActiveSkills(uniqueSkillIds);

        agentSkillRepository.deleteAllByAgentId(agentId);

        if (!uniqueSkillIds.isEmpty()) {
            List<AgentSkill> entities = uniqueSkillIds.stream().map(skillId -> {
                AgentSkill agentSkill = new AgentSkill();
                agentSkill.setAgentId(agentId);
                agentSkill.setSkillId(skillId);
                return agentSkill;
            }).toList();
            agentSkillRepository.saveAll(entities);
        }

        List<SkillResponse> skills = validatedSkills.stream()
                .sorted(Comparator.comparing(Skill::getName, String.CASE_INSENSITIVE_ORDER))
                .map(SkillResponse::from)
                .toList();
        return new AgentSkillsResponse(agentId, skills);
    }

    public AgentSkillsResponse getAgentSkills(Long agentId) {
        ticketBackendClient.verifyAgent(agentId);
        return new AgentSkillsResponse(agentId, loadAgentSkillResponses(agentId));
    }

    private List<SkillResponse> loadAgentSkillResponses(Long agentId) {
        List<Long> skillIds = agentSkillRepository.findByAgentId(agentId).stream()
                .map(AgentSkill::getSkillId)
                .distinct()
                .toList();
        if (skillIds.isEmpty()) {
            return List.of();
        }
        return skillRepository.findAllById(skillIds).stream()
                .sorted(Comparator.comparing(Skill::getName, String.CASE_INSENSITIVE_ORDER))
                .map(SkillResponse::from)
                .toList();
    }

    private List<Skill> loadAndValidateActiveSkills(List<Long> uniqueSkillIds) {
        if (uniqueSkillIds.isEmpty()) {
            return List.of();
        }
        Map<Long, Skill> byId = skillRepository.findAllById(uniqueSkillIds).stream()
                .collect(Collectors.toMap(Skill::getId, Function.identity()));

        List<Skill> result = new ArrayList<>();
        for (Long skillId : uniqueSkillIds) {
            Skill skill = byId.get(skillId);
            if (skill == null) {
                throw new ResourceNotFoundException("Skill not found with id: " + skillId);
            }
            if (!skill.isActive()) {
                throw new BadRequestException("Cannot assign inactive skill '" + skill.getName() + "' to an agent");
            }
            result.add(skill);
        }
        return result;
    }
}
