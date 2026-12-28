package com.runtimerangers.routing.repository;

import com.runtimerangers.routing.entity.Skill;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SkillRepository extends JpaRepository<Skill, Long> {

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    List<Skill> findAllByOrderByNameAsc();

    List<Skill> findByActiveOrderByNameAsc(boolean active);
}
