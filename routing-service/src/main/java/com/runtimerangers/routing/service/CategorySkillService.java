package com.runtimerangers.routing.service;

import com.runtimerangers.routing.client.TicketBackendClient;
import com.runtimerangers.routing.dto.request.CategorySkillRequest;
import com.runtimerangers.routing.dto.response.CategorySkillResponse;
import com.runtimerangers.routing.entity.CategorySkill;
import com.runtimerangers.routing.entity.Skill;
import com.runtimerangers.routing.exception.BadRequestException;
import com.runtimerangers.routing.exception.ResourceNotFoundException;
import com.runtimerangers.routing.repository.CategorySkillRepository;
import com.runtimerangers.routing.repository.SkillRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CategorySkillService {

    private final CategorySkillRepository categorySkillRepository;
    private final SkillRepository skillRepository;
    private final TicketBackendClient ticketBackendClient;

    public List<CategorySkillResponse> listAll() {
        List<CategorySkill> mappings = categorySkillRepository.findAll(Sort.by(Sort.Direction.ASC, "categoryId"));
        if (mappings.isEmpty()) {
            return List.of();
        }
        List<Long> skillIds = mappings.stream().map(CategorySkill::getSkillId).distinct().toList();
        Map<Long, Skill> skillsById = skillRepository.findAllById(skillIds).stream()
                .collect(Collectors.toMap(Skill::getId, Function.identity()));

        return mappings.stream()
                .map(mapping -> toResponse(mapping, skillsById.get(mapping.getSkillId())))
                .toList();
    }

    public CategorySkillResponse getByCategoryId(Long categoryId) {
        CategorySkill mapping = categorySkillRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No skill mapping found for category id: " + categoryId
                ));
        Skill skill = skillRepository.findById(mapping.getSkillId())
                .orElseThrow(() -> new ResourceNotFoundException("Skill not found with id: " + mapping.getSkillId()));
        return toResponse(mapping, skill);
    }

    @Transactional
    public CategorySkillResponse saveOrUpdate(Long categoryId, CategorySkillRequest request) {
        ticketBackendClient.verifyCategoryExists(categoryId);

        Skill skill = skillRepository.findById(request.skillId())
                .orElseThrow(() -> new ResourceNotFoundException("Skill not found with id: " + request.skillId()));
        if (!skill.isActive()) {
            throw new BadRequestException("Cannot map inactive skill '" + skill.getName() + "' to a category");
        }

        CategorySkill mapping = categorySkillRepository.findById(categoryId)
                .orElseGet(() -> {
                    CategorySkill created = new CategorySkill();
                    created.setCategoryId(categoryId);
                    return created;
                });
        mapping.setSkillId(skill.getId());

        CategorySkill saved = categorySkillRepository.save(mapping);
        return toResponse(saved, skill);
    }

    private CategorySkillResponse toResponse(CategorySkill mapping, Skill skill) {
        return new CategorySkillResponse(
                mapping.getCategoryId(),
                mapping.getSkillId(),
                skill != null ? skill.getName() : null,
                skill != null && skill.isActive()
        );
    }
}
