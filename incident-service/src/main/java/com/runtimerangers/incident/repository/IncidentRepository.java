package com.runtimerangers.incident.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.runtimerangers.incident.entity.Incident;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IncidentRepository extends JpaRepository<Incident, Long> {

    Page<Incident> findByAssignedResponderId(Long assignedResponderId, Pageable pageable);
}
