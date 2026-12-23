package com.runtimerangers.incident.repository;

import com.runtimerangers.incident.dto.response.IncidentSummaryResponse;
import com.runtimerangers.incident.entity.Incident;
import com.runtimerangers.incident.enums.IncidentSeverity;
import com.runtimerangers.incident.enums.IncidentStatus;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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

    @Query(
            value = """
        select new com.runtimerangers.incident.dto.response.IncidentSummaryResponse(
            i.id,
            i.code,
            i.title,
            s.name,
            i.severity,
            i.status,
            i.assignedResponderId,
            i.createdAt
        )
        from Incident i
        join i.applicationService s

        where (:status is null or i.status = :status)

          and (:severity is null or i.severity = :severity)

          and (:applicationServiceId is null
               or s.id = :applicationServiceId)

          and (:assignedResponderId is null
               or i.assignedResponderId = :assignedResponderId)

          and (:viewerId is null
               or i.assignedResponderId = :viewerId)

        order by i.createdAt desc, i.id desc
        """,

            countQuery = """
        select count(i)
        from Incident i
        where (:status is null or i.status = :status)

          and (:severity is null or i.severity = :severity)

          and (:applicationServiceId is null
               or i.applicationService.id = :applicationServiceId)

          and (:assignedResponderId is null
               or i.assignedResponderId = :assignedResponderId)

          and (:viewerId is null
               or i.assignedResponderId = :viewerId)
        """
    )
    Page<IncidentSummaryResponse> searchSummary(
            @Param("status") IncidentStatus status,
            @Param("severity") IncidentSeverity severity,
            @Param("applicationServiceId") Long applicationServiceId,
            @Param("assignedResponderId") Long assignedResponderId,
            @Param("viewerId") Long viewerId,
            Pageable pageable
    );
}
