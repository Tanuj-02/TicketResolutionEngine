package com.runtimerangers.ticketresolutionengine.repository;

import com.runtimerangers.ticketresolutionengine.entity.outbox.OutboxEvent;
import com.runtimerangers.ticketresolutionengine.entity.outbox.OutboxStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface OutboxEventRepository
        extends JpaRepository<OutboxEvent, Long> {

    boolean existsByEventId(UUID eventId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
    select e
    from OutboxEvent e
    where
        (e.status = :pending
            and e.nextAttemptAt <= :now)
        or
        (e.status = :processing
            and e.lockedUntil <= :now)
    order by e.createdAt asc
    """)
    List<OutboxEvent> findClaimable(
            @Param("pending") OutboxStatus pending,
            @Param("processing") OutboxStatus processing,
            @Param("now") Instant now,
            Pageable pageable
    );
}