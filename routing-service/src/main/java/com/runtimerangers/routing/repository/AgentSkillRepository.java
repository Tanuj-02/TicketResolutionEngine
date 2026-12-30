package com.runtimerangers.routing.repository;

import com.runtimerangers.routing.entity.AgentSkill;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface AgentSkillRepository extends JpaRepository<AgentSkill, Long> {

    List<AgentSkill> findByAgentId(Long agentId);

    List<AgentSkill> findBySkillId(Long skillId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM AgentSkill a WHERE a.agentId = :agentId")
    void deleteAllByAgentId(@Param("agentId") Long agentId);
}
