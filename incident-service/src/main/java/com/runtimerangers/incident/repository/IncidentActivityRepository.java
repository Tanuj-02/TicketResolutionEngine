package com.runtimerangers.incident.repository;

import com.runtimerangers.incident.entity.IncidentActivity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IncidentActivityRepository extends JpaRepository<IncidentActivity, Long> {

    Page<IncidentActivity> findByIncident_Id(Long incidentId, Pageable pageable);
}
