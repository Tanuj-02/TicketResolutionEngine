package com.runtimerangers.ticketresolutionengine.repository;

import com.runtimerangers.ticketresolutionengine.entity.AgentSkillMapping;
import com.runtimerangers.ticketresolutionengine.enums.AgentSkill;
import com.runtimerangers.ticketresolutionengine.enums.Role;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AgentSkillMappingRepository extends JpaRepository<AgentSkillMapping,Long> {
    List<AgentSkillMapping> findBySkillAndAgent_RoleAndAgent_EnabledTrue(
            AgentSkill skill,
            Role role
    );
}
