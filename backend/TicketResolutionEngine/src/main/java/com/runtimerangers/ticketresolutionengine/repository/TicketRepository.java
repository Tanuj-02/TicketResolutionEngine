package com.runtimerangers.ticketresolutionengine.repository;

import com.runtimerangers.ticketresolutionengine.entity.Ticket;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TicketRepository extends JpaRepository<Ticket, Long> {

    @EntityGraph(attributePaths = {"category", "createdBy", "assignedAgent"})
    Optional<Ticket> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"category", "createdBy", "assignedAgent"})
    List<Ticket> findAllByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = {"category", "createdBy", "assignedAgent"})
    List<Ticket> findByCreatedByIdOrderByCreatedAtDesc(Long createdById);

    @EntityGraph(attributePaths = {"category", "createdBy", "assignedAgent"})
    List<Ticket> findByAssignedAgentIdOrderByCreatedAtDesc(Long assignedAgentId);
}
