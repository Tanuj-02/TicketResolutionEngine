package com.runtimerangers.ticketresolutionengine.repository;

import com.runtimerangers.ticketresolutionengine.entity.ProcessedRoutingEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ProcessedRoutingEventRepository
        extends JpaRepository<ProcessedRoutingEvent, UUID> {
}
