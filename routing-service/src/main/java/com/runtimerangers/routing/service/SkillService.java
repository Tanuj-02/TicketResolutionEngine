package com.runtimerangers.routing.service;

import com.runtimerangers.routing.dto.request.CreateSkillRequest;
import com.runtimerangers.routing.dto.request.UpdateSkillRequest;
import com.runtimerangers.routing.dto.response.SkillResponse;
import com.runtimerangers.routing.entity.Skill;
import com.runtimerangers.routing.exception.ConflictException;
import com.runtimerangers.routing.exception.ResourceNotFoundException;
import com.runtimerangers.routing.repository.SkillRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SkillService {

    private final SkillRepository skillRepository;

    @Transactional
    public SkillResponse create(CreateSkillRequest request) {
        String name = request.name().trim();
        if (skillRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("Skill '" + name + "' already exists");
        }

        Skill skill = new Skill();
        skill.setName(name);
        skill.setDescription(normalizeDescription(request.description()));
        skill.setActive(request.active() == null || request.active());

        return SkillResponse.from(skillRepository.save(skill));
    }

    public List<SkillResponse> list(Boolean active) {
        List<Skill> skills = active == null
                ? skillRepository.findAllByOrderByNameAsc()
                : skillRepository.findByActiveOrderByNameAsc(active);
        return skills.stream().map(SkillResponse::from).toList();
    }

    @Transactional
    public SkillResponse update(Long skillId, UpdateSkillRequest request) {
        Skill skill = skillRepository.findById(skillId)
                .orElseThrow(() -> new ResourceNotFoundException("Skill not found with id: " + skillId));

        String name = request.name().trim();
        if (skillRepository.existsByNameIgnoreCaseAndIdNot(name, skillId)) {
            throw new ConflictException("Skill '" + name + "' already exists");
        }

        skill.setName(name);
        skill.setDescription(normalizeDescription(request.description()));
        if (request.active() != null) {
            skill.setActive(request.active());
        }

        return SkillResponse.from(skillRepository.save(skill));
    }

    private String normalizeDescription(String description) {
        if (description == null) {
            return null;
        }
        String trimmed = description.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
