package com.runtimerangers.incident.repository;

import com.runtimerangers.incident.entity.ApplicationService;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApplicationServiceRepository extends JpaRepository<ApplicationService, Long> {
    boolean existsByNameAndEnvironment(String name, String environment);

    boolean existsByNameAndEnvironmentAndIdNot(
            String name,
            String environment,
            Long id
    );
}
