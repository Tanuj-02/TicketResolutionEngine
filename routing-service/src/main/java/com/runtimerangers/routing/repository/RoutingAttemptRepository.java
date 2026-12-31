package com.runtimerangers.routing.repository;

import com.runtimerangers.routing.entity.RoutingAttempt;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoutingAttemptRepository extends JpaRepository<RoutingAttempt, String> {

    Page<RoutingAttempt> findByTicketId(Long ticketId, Pageable pageable);
}
