package com.runtimerangers.incident.repository;

import com.runtimerangers.incident.entity.Incident;
import com.runtimerangers.incident.enums.IncidentSeverity;
import com.runtimerangers.incident.enums.IncidentStatus;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface IncidentRepository extends JpaRepository<Incident, Long> {
    Optional<Incident> findByIdAndAssignedResponderId(Long id, Long responderId);

    @Query("""
            select i from Incident i
            where (:status is null or i.status = :status)
              and (:severity is null or i.severity = :severity)
              and (:serviceId is null or i.applicationService.id = :serviceId)
              and (:assignee is null or i.assignedResponderId = :assignee)
              and (:viewer is null or i.assignedResponderId = :viewer)
            order by i.createdAt desc, i.id desc
            """)
    Page<Incident> search(IncidentStatus status, IncidentSeverity severity, Long serviceId,
                          Long assignee, Long viewer, Pageable pageable);

    Page<Incident> findByAssignedResponderId(Long assignedResponderId, Pageable pageable);
}
