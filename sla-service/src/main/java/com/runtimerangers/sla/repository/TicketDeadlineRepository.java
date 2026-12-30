package com.runtimerangers.sla.repository;

import com.runtimerangers.sla.entity.TicketDeadline;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TicketDeadlineRepository extends JpaRepository<TicketDeadline, Long> {

    List<TicketDeadline> findByTicketIdIn(Collection<Long> ticketIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM TicketDeadline d WHERE d.ticketId = :ticketId")
    Optional<TicketDeadline> findByIdForUpdate(@Param("ticketId") Long ticketId);

    @Query(
            value = """
                    SELECT d FROM TicketDeadline d
                    WHERE d.dueAt IS NOT NULL
                      AND d.resolvedAt IS NULL
                      AND d.dueAt < :now
                      AND (:priority IS NULL OR UPPER(d.priority) = :priority)
                    ORDER BY d.dueAt ASC, d.ticketId ASC
                    """,
            countQuery = """
                    SELECT COUNT(d) FROM TicketDeadline d
                    WHERE d.dueAt IS NOT NULL
                      AND d.resolvedAt IS NULL
                      AND d.dueAt < :now
                      AND (:priority IS NULL OR UPPER(d.priority) = :priority)
                    """
    )
    Page<TicketDeadline> findActiveEscalations(
            @Param("now") Instant now,
            @Param("priority") String priority,
            Pageable pageable
    );

    @Query(
            value = """
                    SELECT d FROM TicketDeadline d
                    WHERE d.dueAt IS NOT NULL
                      AND d.resolvedAt IS NOT NULL
                      AND d.resolvedAt > d.dueAt
                      AND (:priority IS NULL OR UPPER(d.priority) = :priority)
                    ORDER BY d.dueAt ASC, d.ticketId ASC
                    """,
            countQuery = """
                    SELECT COUNT(d) FROM TicketDeadline d
                    WHERE d.dueAt IS NOT NULL
                      AND d.resolvedAt IS NOT NULL
                      AND d.resolvedAt > d.dueAt
                      AND (:priority IS NULL OR UPPER(d.priority) = :priority)
                    """
    )
    Page<TicketDeadline> findResolvedLateEscalations(
            @Param("priority") String priority,
            Pageable pageable
    );

    @Query(
            value = """
                    SELECT d FROM TicketDeadline d
                    WHERE d.dueAt IS NOT NULL
                      AND ((d.resolvedAt IS NULL AND d.dueAt < :now)
                        OR (d.resolvedAt IS NOT NULL AND d.resolvedAt > d.dueAt))
                      AND (:priority IS NULL OR UPPER(d.priority) = :priority)
                    ORDER BY CASE WHEN d.resolvedAt IS NULL THEN 0 ELSE 1 END ASC, d.dueAt ASC, d.ticketId ASC
                    """,
            countQuery = """
                    SELECT COUNT(d) FROM TicketDeadline d
                    WHERE d.dueAt IS NOT NULL
                      AND ((d.resolvedAt IS NULL AND d.dueAt < :now)
                        OR (d.resolvedAt IS NOT NULL AND d.resolvedAt > d.dueAt))
                      AND (:priority IS NULL OR UPPER(d.priority) = :priority)
                    """
    )
    Page<TicketDeadline> findAllEscalations(
            @Param("now") Instant now,
            @Param("priority") String priority,
            Pageable pageable
    );

    @Query("""
            SELECT COUNT(d) FROM TicketDeadline d
            WHERE d.dueAt IS NOT NULL
              AND d.resolvedAt IS NULL
              AND d.dueAt < :now
              AND (:priority IS NULL OR UPPER(d.priority) = :priority)
            """)
    long countActiveBreaches(@Param("now") Instant now, @Param("priority") String priority);

    @Query("""
            SELECT COUNT(d) FROM TicketDeadline d
            WHERE d.dueAt IS NOT NULL
              AND d.resolvedAt IS NOT NULL
              AND d.resolvedAt > d.dueAt
              AND (:priority IS NULL OR UPPER(d.priority) = :priority)
            """)
    long countResolvedLate(@Param("priority") String priority);
}
