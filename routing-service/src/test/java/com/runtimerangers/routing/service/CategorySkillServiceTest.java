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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CategorySkillServiceTest {

    @Mock
    private CategorySkillRepository categorySkillRepository;

    @Mock
    private SkillRepository skillRepository;

    @Mock
    private TicketBackendClient ticketBackendClient;

    @InjectMocks
    private CategorySkillService categorySkillService;

    @Test
    void saveOrUpdate_validCategoryAndActiveSkill_replacesMapping() {
        Skill skill = new Skill();
        skill.setId(2L);
        skill.setName("Networking");
        skill.setActive(true);

        CategorySkill existing = new CategorySkill();
        existing.setCategoryId(5L);
        existing.setSkillId(1L);

        when(skillRepository.findById(2L)).thenReturn(Optional.of(skill));
        when(categorySkillRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(categorySkillRepository.save(any(CategorySkill.class))).thenAnswer(inv -> inv.getArgument(0));

        CategorySkillResponse response = categorySkillService.saveOrUpdate(5L, new CategorySkillRequest(2L));

        verify(ticketBackendClient).verifyCategoryExists(5L);
        assertEquals(5L, response.categoryId());
        assertEquals(2L, response.skillId());
        assertEquals("Networking", response.skillName());
    }

    @Test
    void saveOrUpdate_inactiveSkillOrMissingCategory_throwsExpectedException() {
        doThrow(new ResourceNotFoundException("Category not found with id: 999"))
                .when(ticketBackendClient).verifyCategoryExists(999L);

        assertThrows(ResourceNotFoundException.class,
                () -> categorySkillService.saveOrUpdate(999L, new CategorySkillRequest(1L)));

        Skill inactive = new Skill();
        inactive.setId(3L);
        inactive.setName("Legacy");
        inactive.setActive(false);
        when(skillRepository.findById(3L)).thenReturn(Optional.of(inactive));

        assertThrows(BadRequestException.class,
                () -> categorySkillService.saveOrUpdate(5L, new CategorySkillRequest(3L)));
    }
}
