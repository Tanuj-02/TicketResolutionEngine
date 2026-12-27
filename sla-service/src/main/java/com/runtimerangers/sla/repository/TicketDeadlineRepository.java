package com.runtimerangers.sla.repository;

import com.runtimerangers.sla.entity.TicketDeadline;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TicketDeadlineRepository extends JpaRepository<TicketDeadline, Long> {
}
