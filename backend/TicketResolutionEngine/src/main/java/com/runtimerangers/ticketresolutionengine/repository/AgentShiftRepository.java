package com.runtimerangers.ticketresolutionengine.repository;

import com.runtimerangers.ticketresolutionengine.entity.AgentShift;
import com.runtimerangers.ticketresolutionengine.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AgentShiftRepository
        extends JpaRepository<AgentShift, Long> {

    List<AgentShift> findByAgent_IdIn(List<Long> agentIds);
}
