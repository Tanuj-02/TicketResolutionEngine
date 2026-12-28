package com.runtimerangers.routing.service;

import com.runtimerangers.routing.dto.request.CreateSkillRequest;
import com.runtimerangers.routing.dto.request.UpdateSkillRequest;
import com.runtimerangers.routing.dto.response.SkillResponse;
import com.runtimerangers.routing.entity.Skill;
import com.runtimerangers.routing.exception.ConflictException;
import com.runtimerangers.routing.exception.ResourceNotFoundException;
import com.runtimerangers.routing.repository.SkillRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SkillServiceTest {

    @Mock
    private SkillRepository skillRepository;

    @InjectMocks
    private SkillService skillService;

    @Test
    void create_trimsFieldsAndDefaultsActiveTrue() {
        when(skillRepository.existsByNameIgnoreCase("Java")).thenReturn(false);
        when(skillRepository.save(any(Skill.class))).thenAnswer(inv -> {
            Skill s = inv.getArgument(0);
            s.setId(1L);
            return s;
        });

        SkillResponse response = skillService.create(new CreateSkillRequest("  Java  ", "  Spring Boot  ", null));

        assertEquals(1L, response.id());
        assertEquals("Java", response.name());
        assertEquals("Spring Boot", response.description());
        assertTrue(response.active());
    }

    @Test
    void create_duplicateName_throwsConflict() {
        when(skillRepository.existsByNameIgnoreCase("Java")).thenReturn(true);
        assertThrows(ConflictException.class,
                () -> skillService.create(new CreateSkillRequest("Java", null, true)));
        verify(skillRepository, never()).save(any());
    }

    @Test
    void list_filtersByActiveWhenProvided() {
        Skill activeSkill = new Skill();
        activeSkill.setId(1L);
        activeSkill.setName("Java");
        activeSkill.setActive(true);

        when(skillRepository.findByActiveOrderByNameAsc(true)).thenReturn(List.of(activeSkill));

        List<SkillResponse> result = skillService.list(true);
        assertEquals(1, result.size());
        assertEquals("Java", result.get(0).name());
    }

    @Test
    void update_missingOrDuplicate_throwsExpectedExceptions() {
        when(skillRepository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class,
                () -> skillService.update(99L, new UpdateSkillRequest("Go", null, true)));

        Skill existing = new Skill();
        existing.setId(2L);
        existing.setName("Python");
        when(skillRepository.findById(2L)).thenReturn(Optional.of(existing));
        when(skillRepository.existsByNameIgnoreCaseAndIdNot("Java", 2L)).thenReturn(true);

        assertThrows(ConflictException.class,
                () -> skillService.update(2L, new UpdateSkillRequest("Java", null, true)));
    }
}
