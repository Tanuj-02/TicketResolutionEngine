package com.runtimerangers.incident.repository;

import com.runtimerangers.incident.entity.ApplicationService;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface ApplicationServiceRepository extends JpaRepository<ApplicationService, Long> {
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select s from ApplicationService s where s.id = :id")
    Optional<ApplicationService> findForIncidentCreation(Long id);
}
