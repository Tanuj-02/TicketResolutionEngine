package com.runtimerangers.ticketresolutionengine.repository;

import com.runtimerangers.ticketresolutionengine.entity.TicketComment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TicketCommentRepository extends JpaRepository<TicketComment, Long> {

    @Query("""
            SELECT c FROM TicketComment c
            JOIN FETCH c.author
            LEFT JOIN FETCH c.parentComment
            WHERE c.ticket.id = :ticketId
            ORDER BY c.createdAt ASC, c.id ASC
            """)
    List<TicketComment> findAllByTicketIdWithAuthorAndParent(@Param("ticketId") Long ticketId);

    @Query("""
            SELECT c FROM TicketComment c
            JOIN FETCH c.author
            JOIN FETCH c.ticket
            LEFT JOIN FETCH c.parentComment
            WHERE c.id = :commentId AND c.ticket.id = :ticketId
            """)
    Optional<TicketComment> findByIdAndTicketIdWithDetails(
            @Param("commentId") Long commentId,
            @Param("ticketId") Long ticketId
    );

    boolean existsByParentCommentIdAndDeletedFalse(Long parentCommentId);

    long countByTicketIdAndDeletedFalse(Long ticketId);
}
