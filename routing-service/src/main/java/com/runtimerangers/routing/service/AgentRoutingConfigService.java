package com.runtimerangers.routing.service;

import com.runtimerangers.routing.client.TicketBackendClient;
import com.runtimerangers.routing.dto.request.AgentCapacityRequest;
import com.runtimerangers.routing.dto.request.AgentShiftsRequest;
import com.runtimerangers.routing.dto.request.AgentSkillsRequest;
import com.runtimerangers.routing.dto.request.ShiftWindowRequest;
import com.runtimerangers.routing.dto.response.AgentCapacityResponse;
import com.runtimerangers.routing.dto.response.AgentShiftsResponse;
import com.runtimerangers.routing.dto.response.AgentSkillsResponse;
import com.runtimerangers.routing.dto.response.ShiftWindowResponse;
import com.runtimerangers.routing.dto.response.SkillResponse;
import com.runtimerangers.routing.entity.AgentCapacity;
import com.runtimerangers.routing.entity.AgentShift;
import com.runtimerangers.routing.entity.AgentSkill;
import com.runtimerangers.routing.entity.Skill;
import com.runtimerangers.routing.exception.BadRequestException;
import com.runtimerangers.routing.exception.ResourceNotFoundException;
import com.runtimerangers.routing.repository.AgentCapacityRepository;
import com.runtimerangers.routing.repository.AgentShiftRepository;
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
    private final AgentShiftRepository agentShiftRepository;
    private final AgentCapacityRepository agentCapacityRepository;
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

    @Transactional
    public AgentShiftsResponse replaceAgentShifts(Long agentId, AgentShiftsRequest request) {
        ticketBackendClient.verifyAgent(agentId);
        List<AgentShift> saved = persistShifts(agentId, request.shifts());
        return new AgentShiftsResponse(agentId, saved.stream().map(ShiftWindowResponse::from).toList());
    }

    @Transactional
    public AgentCapacityResponse saveOrUpdateCapacity(Long agentId, AgentCapacityRequest request) {
        ticketBackendClient.verifyAgent(agentId);
        AgentCapacity saved = persistCapacity(agentId, request.maxActive());
        return new AgentCapacityResponse(saved.getAgentId(), saved.getMaxActive());
    }

    protected AgentCapacity persistCapacity(Long agentId, Integer maxActive) {
        if (maxActive == null || maxActive < 0) {
            throw new BadRequestException("Agent capacity cannot be negative.");
        }
        AgentCapacity capacity = agentCapacityRepository.findById(agentId)
                .orElseGet(() -> {
                    AgentCapacity created = new AgentCapacity();
                    created.setAgentId(agentId);
                    return created;
                });
        capacity.setMaxActive(maxActive);
        return agentCapacityRepository.save(capacity);
    }

    protected List<AgentShift> persistShifts(Long agentId, List<ShiftWindowRequest> shiftRequests) {
        validateShiftWindows(shiftRequests);
        agentShiftRepository.deleteAllByAgentId(agentId);

        if (shiftRequests.isEmpty()) {
            return List.of();
        }

        List<AgentShift> toSave = shiftRequests.stream()
                .sorted(Comparator.comparing(ShiftWindowRequest::startsAt))
                .map(req -> {
                    AgentShift shift = new AgentShift();
                    shift.setAgentId(agentId);
                    shift.setStartsAt(req.startsAt());
                    shift.setEndsAt(req.endsAt());
                    return shift;
                })
                .toList();
        return agentShiftRepository.saveAll(toSave);
    }

    private void validateShiftWindows(List<ShiftWindowRequest> shiftRequests) {
        for (ShiftWindowRequest shift : shiftRequests) {
            if (shift.startsAt() == null || shift.endsAt() == null) {
                throw new BadRequestException("Invalid shift: both start time and end time are required.");
            }
            if (!shift.startsAt().isBefore(shift.endsAt())) {
                throw new BadRequestException("Invalid shift: start time must be earlier than end time.");
            }
        }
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
