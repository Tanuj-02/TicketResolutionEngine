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

    @Query(
            value = """
                    SELECT d FROM TicketDeadline d
                    WHERE d.ticketId IN :ticketIds
                      AND d.dueAt IS NOT NULL
                      AND (:priority IS NULL OR UPPER(d.priority) = :priority)
                      AND (
                            (
                              d.resolvedAt IS NULL
                              AND d.ticketId NOT IN :solvedTicketIds
                              AND (
                                    (:type IS NULL AND (
                                          d.dueAt < :now
                                       OR (d.warnAt IS NOT NULL AND d.warnAt <= :now)
                                       OR EXISTS (SELECT 1 FROM SlaAlert a WHERE a.ticketId = d.ticketId AND a.kind IN ('WARNING', 'BREACH'))
                                    ))
                                 OR (:type = 'BREACH' AND (
                                          d.dueAt < :now
                                       OR EXISTS (SELECT 1 FROM SlaAlert a WHERE a.ticketId = d.ticketId AND a.kind = 'BREACH')
                                    ))
                                 OR (:type = 'WARNING' AND NOT (
                                          d.dueAt < :now
                                       OR EXISTS (SELECT 1 FROM SlaAlert a WHERE a.ticketId = d.ticketId AND a.kind = 'BREACH')
                                    ) AND (
                                          (d.warnAt IS NOT NULL AND d.warnAt <= :now)
                                       OR EXISTS (SELECT 1 FROM SlaAlert a WHERE a.ticketId = d.ticketId AND a.kind = 'WARNING')
                                    ))
                              )
                            )
                         OR (
                              :includeResolved = true
                              AND (d.resolvedAt IS NOT NULL OR d.ticketId IN :solvedTicketIds)
                              AND (
                                    (:type IS NULL AND (
                                          (d.resolvedAt IS NOT NULL AND d.resolvedAt > d.dueAt)
                                       OR EXISTS (SELECT 1 FROM SlaAlert a WHERE a.ticketId = d.ticketId AND a.kind IN ('WARNING', 'BREACH'))
                                    ))
                                 OR (:type = 'BREACH' AND (
                                          (d.resolvedAt IS NOT NULL AND d.resolvedAt > d.dueAt)
                                       OR EXISTS (SELECT 1 FROM SlaAlert a WHERE a.ticketId = d.ticketId AND a.kind = 'BREACH')
                                    ))
                                 OR (:type = 'WARNING' AND NOT (
                                          (d.resolvedAt IS NOT NULL AND d.resolvedAt > d.dueAt)
                                       OR EXISTS (SELECT 1 FROM SlaAlert a WHERE a.ticketId = d.ticketId AND a.kind = 'BREACH')
                                    ) AND EXISTS (SELECT 1 FROM SlaAlert a WHERE a.ticketId = d.ticketId AND a.kind = 'WARNING'))
                              )
                            )
                      )
                    """,
            countQuery = """
                    SELECT COUNT(d) FROM TicketDeadline d
                    WHERE d.ticketId IN :ticketIds
                      AND d.dueAt IS NOT NULL
                      AND (:priority IS NULL OR UPPER(d.priority) = :priority)
                      AND (
                            (
                              d.resolvedAt IS NULL
                              AND d.ticketId NOT IN :solvedTicketIds
                              AND (
                                    (:type IS NULL AND (
                                          d.dueAt < :now
                                       OR (d.warnAt IS NOT NULL AND d.warnAt <= :now)
                                       OR EXISTS (SELECT 1 FROM SlaAlert a WHERE a.ticketId = d.ticketId AND a.kind IN ('WARNING', 'BREACH'))
                                    ))
                                 OR (:type = 'BREACH' AND (
                                          d.dueAt < :now
                                       OR EXISTS (SELECT 1 FROM SlaAlert a WHERE a.ticketId = d.ticketId AND a.kind = 'BREACH')
                                    ))
                                 OR (:type = 'WARNING' AND NOT (
                                          d.dueAt < :now
                                       OR EXISTS (SELECT 1 FROM SlaAlert a WHERE a.ticketId = d.ticketId AND a.kind = 'BREACH')
                                    ) AND (
                                          (d.warnAt IS NOT NULL AND d.warnAt <= :now)
                                       OR EXISTS (SELECT 1 FROM SlaAlert a WHERE a.ticketId = d.ticketId AND a.kind = 'WARNING')
                                    ))
                              )
                            )
                         OR (
                              :includeResolved = true
                              AND (d.resolvedAt IS NOT NULL OR d.ticketId IN :solvedTicketIds)
                              AND (
                                    (:type IS NULL AND (
                                          (d.resolvedAt IS NOT NULL AND d.resolvedAt > d.dueAt)
                                       OR EXISTS (SELECT 1 FROM SlaAlert a WHERE a.ticketId = d.ticketId AND a.kind IN ('WARNING', 'BREACH'))
                                    ))
                                 OR (:type = 'BREACH' AND (
                                          (d.resolvedAt IS NOT NULL AND d.resolvedAt > d.dueAt)
                                       OR EXISTS (SELECT 1 FROM SlaAlert a WHERE a.ticketId = d.ticketId AND a.kind = 'BREACH')
                                    ))
                                 OR (:type = 'WARNING' AND NOT (
                                          (d.resolvedAt IS NOT NULL AND d.resolvedAt > d.dueAt)
                                       OR EXISTS (SELECT 1 FROM SlaAlert a WHERE a.ticketId = d.ticketId AND a.kind = 'BREACH')
                                    ) AND EXISTS (SELECT 1 FROM SlaAlert a WHERE a.ticketId = d.ticketId AND a.kind = 'WARNING'))
                              )
                            )
                      )
                    """
    )
    Page<TicketDeadline> findAgentAlertDeadlines(
            @Param("ticketIds") Collection<Long> ticketIds,
            @Param("solvedTicketIds") Collection<Long> solvedTicketIds,
            @Param("now") Instant now,
            @Param("priority") String priority,
            @Param("type") String type,
            @Param("includeResolved") boolean includeResolved,
            Pageable pageable
    );

    @Query("""
            SELECT COUNT(d) FROM TicketDeadline d
            WHERE d.ticketId IN :ticketIds
              AND d.dueAt IS NOT NULL
              AND (:priority IS NULL OR UPPER(d.priority) = :priority)
              AND (
                    (
                      d.resolvedAt IS NULL
                      AND d.ticketId NOT IN :solvedTicketIds
                      AND NOT (
                            d.dueAt < :now
                         OR EXISTS (SELECT 1 FROM SlaAlert a WHERE a.ticketId = d.ticketId AND a.kind = 'BREACH')
                      )
                      AND (
                            (d.warnAt IS NOT NULL AND d.warnAt <= :now)
                         OR EXISTS (SELECT 1 FROM SlaAlert a WHERE a.ticketId = d.ticketId AND a.kind = 'WARNING')
                      )
                    )
                 OR (
                      :includeResolved = true
                      AND (d.resolvedAt IS NOT NULL OR d.ticketId IN :solvedTicketIds)
                      AND NOT (
                            (d.resolvedAt IS NOT NULL AND d.resolvedAt > d.dueAt)
                         OR EXISTS (SELECT 1 FROM SlaAlert a WHERE a.ticketId = d.ticketId AND a.kind = 'BREACH')
                      )
                      AND EXISTS (SELECT 1 FROM SlaAlert a WHERE a.ticketId = d.ticketId AND a.kind = 'WARNING')
                    )
              )
            """)
    long countAgentWarningAlerts(
            @Param("ticketIds") Collection<Long> ticketIds,
            @Param("solvedTicketIds") Collection<Long> solvedTicketIds,
            @Param("now") Instant now,
            @Param("priority") String priority,
            @Param("includeResolved") boolean includeResolved
    );

    @Query("""
            SELECT COUNT(d) FROM TicketDeadline d
            WHERE d.ticketId IN :ticketIds
              AND d.dueAt IS NOT NULL
              AND (:priority IS NULL OR UPPER(d.priority) = :priority)
              AND (
                    (
                      d.resolvedAt IS NULL
                      AND d.ticketId NOT IN :solvedTicketIds
                      AND (
                            d.dueAt < :now
                         OR EXISTS (SELECT 1 FROM SlaAlert a WHERE a.ticketId = d.ticketId AND a.kind = 'BREACH')
                      )
                    )
                 OR (
                      :includeResolved = true
                      AND (d.resolvedAt IS NOT NULL OR d.ticketId IN :solvedTicketIds)
                      AND (
                            (d.resolvedAt IS NOT NULL AND d.resolvedAt > d.dueAt)
                         OR EXISTS (SELECT 1 FROM SlaAlert a WHERE a.ticketId = d.ticketId AND a.kind = 'BREACH')
                      )
                    )
              )
            """)
    long countAgentBreachAlerts(
            @Param("ticketIds") Collection<Long> ticketIds,
            @Param("solvedTicketIds") Collection<Long> solvedTicketIds,
            @Param("now") Instant now,
            @Param("priority") String priority,
            @Param("includeResolved") boolean includeResolved
    );

    @Query("""
            SELECT COUNT(d) FROM TicketDeadline d
            WHERE d.ticketId IN :ticketIds
              AND d.dueAt IS NOT NULL
              AND d.resolvedAt IS NULL
              AND d.ticketId NOT IN :solvedTicketIds
              AND (:priority IS NULL OR UPPER(d.priority) = :priority)
              AND (
                    d.dueAt < :now
                 OR (d.warnAt IS NOT NULL AND d.warnAt <= :now)
                 OR EXISTS (SELECT 1 FROM SlaAlert a WHERE a.ticketId = d.ticketId AND a.kind IN ('WARNING', 'BREACH'))
              )
            """)
    long countAgentActiveAlerts(
            @Param("ticketIds") Collection<Long> ticketIds,
            @Param("solvedTicketIds") Collection<Long> solvedTicketIds,
            @Param("now") Instant now,
            @Param("priority") String priority
    );
}
