package com.runtimerangers.sla.repository;

import com.runtimerangers.sla.entity.TicketDeadline;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;

public interface TicketDeadlineRepository extends JpaRepository<TicketDeadline, Long> {

    @Query(
            value = """
                    SELECT d FROM TicketDeadline d
                    WHERE d.dueAt IS NOT NULL
                      AND ((d.resolvedAt IS NULL AND d.dueAt < :now)
                        OR (d.resolvedAt IS NOT NULL AND d.resolvedAt > d.dueAt))
                    ORDER BY CASE WHEN d.resolvedAt IS NULL THEN 0 ELSE 1 END ASC, d.dueAt ASC, d.ticketId ASC
                    """,
            countQuery = """
                    SELECT COUNT(d) FROM TicketDeadline d
                    WHERE d.dueAt IS NOT NULL
                      AND ((d.resolvedAt IS NULL AND d.dueAt < :now)
                        OR (d.resolvedAt IS NOT NULL AND d.resolvedAt > d.dueAt))
                    """
    )
    Page<TicketDeadline> findEscalations(@Param("now") Instant now, Pageable pageable);

    @Query("""
            SELECT COUNT(d) FROM TicketDeadline d
            WHERE d.dueAt IS NOT NULL AND d.resolvedAt IS NULL AND d.dueAt < :now
            """)
    long countActiveBreaches(@Param("now") Instant now);

    @Query("""
            SELECT COUNT(d) FROM TicketDeadline d
            WHERE d.dueAt IS NOT NULL AND d.resolvedAt IS NOT NULL AND d.resolvedAt > d.dueAt
            """)
    long countResolvedLate();
}
