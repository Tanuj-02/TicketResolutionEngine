
package com.runtimerangers.ticketresolutionengine.repository;
import com.runtimerangers.ticketresolutionengine.enums.TicketStatus;
import com.runtimerangers.ticketresolutionengine.entity.Ticket;

import org.springframework.data.jpa.repository.JpaRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import com.runtimerangers.ticketresolutionengine.dto.response.SolvedTicketCandidate;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TicketRepository
        extends JpaRepository<Ticket, Long> {

    // Existing Agent Methods - Keep These

    List<Ticket> findByAssignedAgent_IdOrderByCreatedAtDesc(
            Long agentId
    );

    Optional<Ticket> findByIdAndAssignedAgent_Id(
            Long ticketId,
            Long agentId
    );


    // Employee: Get tickets created by a specific employee

    Page<Ticket> findByCreatedBy_IdOrderByCreatedAtDesc(
            Long employeeId,
            Pageable pageable
    );

    @Query("""
            select t from Ticket t
            where t.category.id = :categoryId and t.status in :statuses
              and t.resolution is not null
              and trim(t.resolution) <> ''
            """)
    Page<Ticket> findSolvedTickets(Long categoryId, List<TicketStatus> statuses, Pageable pageable);

    @Query("""
            select new com.runtimerangers.ticketresolutionengine.dto.response.SolvedTicketCandidate(
                t.id, t.category.id, t.title, t.description, t.resolution)
            from Ticket t
            where t.category.id = :categoryId and t.status in :statuses
              and t.resolution is not null
              and trim(t.resolution) <> ''
            """)
    Page<SolvedTicketCandidate> findSolvedCandidates(Long categoryId, List<TicketStatus> statuses, Pageable pageable);

    long countByAssignedAgent_IdAndStatusIn(
            Long agentId,
            Collection<TicketStatus> statuses
    );

}
