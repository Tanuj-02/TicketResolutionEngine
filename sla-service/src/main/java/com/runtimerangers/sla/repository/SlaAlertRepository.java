package com.runtimerangers.sla.repository;

import com.runtimerangers.sla.entity.SlaAlert;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SlaAlertRepository extends JpaRepository<SlaAlert, Long> {
}
