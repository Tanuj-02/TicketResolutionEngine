package com.runtimerangers.incident.repository;

import com.runtimerangers.incident.entity.ApplicationService;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApplicationServiceRepository extends JpaRepository<ApplicationService, Long> {
}
