
package com.runtimerangers.ticketresolutionengine.repository;

import com.runtimerangers.ticketresolutionengine.entity.Ticket;

import org.springframework.data.jpa.repository.JpaRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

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

}
