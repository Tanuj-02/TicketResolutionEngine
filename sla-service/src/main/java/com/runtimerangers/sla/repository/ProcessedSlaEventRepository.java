package com.runtimerangers.sla.repository;

import com.runtimerangers.sla.entity.ProcessedSlaEvent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProcessedSlaEventRepository extends JpaRepository<ProcessedSlaEvent, String> {
}
