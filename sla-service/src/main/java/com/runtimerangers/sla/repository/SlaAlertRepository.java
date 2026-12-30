package com.runtimerangers.sla.repository;

import com.runtimerangers.sla.entity.SlaAlert;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface SlaAlertRepository extends JpaRepository<SlaAlert, Long> {

    List<SlaAlert> findByTicketIdOrderByTriggeredAtAscIdAsc(Long ticketId);

    List<SlaAlert> findByTicketIdInOrderByTriggeredAtAscIdAsc(Collection<Long> ticketIds);
}
