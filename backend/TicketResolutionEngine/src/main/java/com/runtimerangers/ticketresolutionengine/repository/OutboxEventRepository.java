package com.runtimerangers.ticketresolutionengine.repository;

import com.runtimerangers.ticketresolutionengine.entity.outbox.OutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface OutboxEventRepository
        extends JpaRepository<OutboxEvent, Long> {

    boolean existsByEventId(UUID eventId);
}