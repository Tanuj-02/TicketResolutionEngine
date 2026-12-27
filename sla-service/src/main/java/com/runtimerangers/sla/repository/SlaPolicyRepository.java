package com.runtimerangers.sla.repository;

import com.runtimerangers.sla.entity.SlaPolicy;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SlaPolicyRepository extends JpaRepository<SlaPolicy, String> {
}
