package com.runtimerangers.ticketresolutionengine.repository;

import com.runtimerangers.ticketresolutionengine.entity.Ticket;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TicketRepository
        extends JpaRepository<Ticket, Long> {

    List<Ticket> findByAssignedAgent_IdOrderByCreatedAtDesc(
            Long agentId
    );

    Optional<Ticket> findByIdAndAssignedAgent_Id(
            Long ticketId,
            Long agentId
    );
}

