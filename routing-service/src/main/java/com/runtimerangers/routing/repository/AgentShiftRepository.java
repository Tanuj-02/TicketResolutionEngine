package com.runtimerangers.routing.repository;

import com.runtimerangers.routing.entity.AgentShift;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface AgentShiftRepository extends JpaRepository<AgentShift, Long> {

    List<AgentShift> findByAgentIdOrderByStartsAtAsc(Long agentId);

    List<AgentShift> findByAgentIdIn(List<Long> agentIds);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM AgentShift s WHERE s.agentId = :agentId")
    void deleteAllByAgentId(@Param("agentId") Long agentId);
}
