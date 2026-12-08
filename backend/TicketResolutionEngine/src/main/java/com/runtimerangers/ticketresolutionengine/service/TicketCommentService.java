package com.runtimerangers.ticketresolutionengine.service;

import com.runtimerangers.ticketresolutionengine.dto.request.CreateCommentRequest;
import com.runtimerangers.ticketresolutionengine.dto.request.UpdateCommentRequest;
import com.runtimerangers.ticketresolutionengine.dto.response.CommentResponse;
import com.runtimerangers.ticketresolutionengine.dto.response.DeleteCommentResponse;
import com.runtimerangers.ticketresolutionengine.dto.response.TicketCommentsResponse;
import com.runtimerangers.ticketresolutionengine.entity.Ticket;
import com.runtimerangers.ticketresolutionengine.entity.TicketComment;
import com.runtimerangers.ticketresolutionengine.entity.User;
import com.runtimerangers.ticketresolutionengine.enums.Role;
import com.runtimerangers.ticketresolutionengine.exception.BadRequestException;
import com.runtimerangers.ticketresolutionengine.exception.InvalidTicketOperationException;
import com.runtimerangers.ticketresolutionengine.exception.ResourceNotFoundException;
import com.runtimerangers.ticketresolutionengine.exception.UnauthorizedOperationException;
import com.runtimerangers.ticketresolutionengine.repository.TicketCommentRepository;
import com.runtimerangers.ticketresolutionengine.repository.TicketRepository;
import com.runtimerangers.ticketresolutionengine.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class TicketCommentService {

    public static final int MAX_COMMENT_LENGTH = 2000;
    public static final String DELETED_COMMENT_PLACEHOLDER = "This comment was deleted";

    private final TicketCommentRepository ticketCommentRepository;
    private final TicketRepository ticketRepository;
    private final UserRepository userRepository;

    @Transactional
    public CommentResponse addComment(Long ticketId, CreateCommentRequest request, String userEmail) {
        User currentUser = loadAuthenticatedUser(userEmail);
        Ticket ticket = loadTicketWithDetails(ticketId);
        verifyTicketAccess(ticket, currentUser);

        String normalizedContent = normalizeAndValidateContent(request.getContent());

        TicketComment comment = TicketComment.builder()
                .ticket(ticket)
                .author(currentUser)
                .parentComment(null)
                .content(normalizedContent)
                .deleted(false)
                .build();

        TicketComment saved = ticketCommentRepository.save(comment);
        return toResponse(saved, currentUser);
    }

    @Transactional
    public CommentResponse replyToComment(
            Long ticketId,
            Long parentCommentId,
            CreateCommentRequest request,
            String userEmail
    ) {
        User currentUser = loadAuthenticatedUser(userEmail);
        Ticket ticket = loadTicketWithDetails(ticketId);
        verifyTicketAccess(ticket, currentUser);

        TicketComment parentComment = ticketCommentRepository.findById(parentCommentId)
                .orElseThrow(() -> new ResourceNotFoundException("Comment", "id", parentCommentId));

        if (!parentComment.getTicket().getId().equals(ticketId)) {
            throw new InvalidTicketOperationException(
                    "Parent comment does not belong to ticket " + ticketId
            );
        }

        if (parentComment.isDeleted()) {
            throw new InvalidTicketOperationException("Cannot reply to a deleted comment");
        }

        String normalizedContent = normalizeAndValidateContent(request.getContent());

        TicketComment reply = TicketComment.builder()
                .ticket(ticket)
                .author(currentUser)
                .parentComment(parentComment)
                .content(normalizedContent)
                .deleted(false)
                .build();

        TicketComment saved = ticketCommentRepository.save(reply);
        return toResponse(saved, currentUser);
    }

    @Transactional(readOnly = true)
    public TicketCommentsResponse getTicketComments(Long ticketId, String userEmail, int page, int size) {
        User currentUser = loadAuthenticatedUser(userEmail);
        Ticket ticket = loadTicketWithDetails(ticketId);
        verifyTicketAccess(ticket, currentUser);

        List<TicketComment> allComments = ticketCommentRepository.findAllByTicketIdWithAuthorAndParent(ticketId);
        long activeCount = ticketCommentRepository.countByTicketIdAndDeletedFalse(ticketId);

        List<CommentResponse> topLevelTree = buildCommentTree(allComments, currentUser);

        long totalTopLevel = topLevelTree.size();
        int totalPages = totalTopLevel == 0 ? 0 : (int) Math.ceil((double) totalTopLevel / size);
        int fromIndex = Math.min(page * size, topLevelTree.size());
        int toIndex = Math.min(fromIndex + size, topLevelTree.size());
        List<CommentResponse> pagedComments = new ArrayList<>(topLevelTree.subList(fromIndex, toIndex));

        return TicketCommentsResponse.builder()
                .ticketId(ticketId)
                .totalComments(activeCount)
                .page(page)
                .size(size)
                .totalTopLevelComments(totalTopLevel)
                .totalPages(totalPages)
                .comments(pagedComments)
                .build();
    }

    @Transactional(readOnly = true)
    public CommentResponse getCommentById(Long ticketId, Long commentId, String userEmail) {
        User currentUser = loadAuthenticatedUser(userEmail);
        Ticket ticket = loadTicketWithDetails(ticketId);
        verifyTicketAccess(ticket, currentUser);

        TicketComment comment = ticketCommentRepository.findByIdAndTicketIdWithDetails(commentId, ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Comment", "id", commentId));

        if (comment.isDeleted() && !ticketCommentRepository.existsByParentCommentIdAndDeletedFalse(commentId)) {
            throw new ResourceNotFoundException("Comment", "id", commentId);
        }

        return toResponse(comment, currentUser);
    }

    @Transactional
    public CommentResponse updateComment(
            Long ticketId,
            Long commentId,
            UpdateCommentRequest request,
            String userEmail
    ) {
        User currentUser = loadAuthenticatedUser(userEmail);
        Ticket ticket = loadTicketWithDetails(ticketId);
        verifyTicketAccess(ticket, currentUser);

        TicketComment comment = ticketCommentRepository.findByIdAndTicketIdWithDetails(commentId, ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Comment", "id", commentId));

        if (comment.isDeleted()) {
            throw new InvalidTicketOperationException("Cannot edit a deleted comment");
        }

        if (!canModifyComment(comment, currentUser)) {
            throw new UnauthorizedOperationException("You do not have permission to edit this comment");
        }

        String normalizedContent = normalizeAndValidateContent(request.getContent());
        comment.setContent(normalizedContent);
        comment.setUpdatedAt(LocalDateTime.now());

        TicketComment updated = ticketCommentRepository.save(comment);
        return toResponse(updated, currentUser);
    }

    @Transactional
    public DeleteCommentResponse deleteComment(Long ticketId, Long commentId, String userEmail) {
        User currentUser = loadAuthenticatedUser(userEmail);
        Ticket ticket = loadTicketWithDetails(ticketId);
        verifyTicketAccess(ticket, currentUser);

        TicketComment comment = ticketCommentRepository.findByIdAndTicketIdWithDetails(commentId, ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Comment", "id", commentId));

        if (comment.isDeleted()) {
            throw new InvalidTicketOperationException("Comment is already deleted");
        }

        if (!canModifyComment(comment, currentUser)) {
            throw new UnauthorizedOperationException("You do not have permission to delete this comment");
        }

        comment.setDeleted(true);
        ticketCommentRepository.save(comment);

        return DeleteCommentResponse.builder()
                .id(comment.getId())
                .ticketId(ticketId)
                .deleted(true)
                .message("Comment deleted successfully")
                .build();
    }

    private User loadAuthenticatedUser(String userEmail) {
        if (userEmail == null || userEmail.isBlank()) {
            throw new UnauthorizedOperationException("Authenticated user context is missing");
        }
        return userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", userEmail));
    }

    private Ticket loadTicketWithDetails(Long ticketId) {
        return ticketRepository.findWithDetailsById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket", "id", ticketId));
    }

    private void verifyTicketAccess(Ticket ticket, User user) {
        if (user.getRole() == Role.ADMIN) {
            return;
        }
        if (user.getRole() == Role.AGENT) {
            boolean isAssignedAgent = ticket.getAssignedAgent() != null
                    && ticket.getAssignedAgent().getId().equals(user.getId());
            if (!isAssignedAgent) {
                throw new UnauthorizedOperationException("Support agents can only access discussions on assigned tickets");
            }
            return;
        }
        boolean isCreator = ticket.getCreatedBy() != null
                && ticket.getCreatedBy().getId().equals(user.getId());
        if (!isCreator) {
            throw new UnauthorizedOperationException("You are not authorized to access this ticket's discussion");
        }
    }

    private boolean canModifyComment(TicketComment comment, User currentUser) {
        if (currentUser.getRole() == Role.ADMIN) {
            return true;
        }
        return comment.getAuthor() != null && comment.getAuthor().getId().equals(currentUser.getId());
    }

    private String normalizeAndValidateContent(String rawContent) {
        if (rawContent == null) {
            throw new BadRequestException("Comment cannot be empty");
        }
        String trimmed = rawContent.trim();
        if (trimmed.isEmpty()) {
            throw new BadRequestException("Comment cannot be empty");
        }
        if (trimmed.length() > MAX_COMMENT_LENGTH) {
            throw new BadRequestException("Comment cannot exceed " + MAX_COMMENT_LENGTH + " characters");
        }
        return trimmed;
    }

    private List<CommentResponse> buildCommentTree(List<TicketComment> allComments, User currentUser) {
        Map<Long, CommentResponse> nodeMap = new LinkedHashMap<>();
        List<CommentResponse> roots = new ArrayList<>();

        for (TicketComment entity : allComments) {
            nodeMap.put(entity.getId(), toResponse(entity, currentUser));
        }

        for (TicketComment entity : allComments) {
            CommentResponse node = nodeMap.get(entity.getId());
            if (entity.getParentComment() == null) {
                roots.add(node);
            } else {
                CommentResponse parentNode = nodeMap.get(entity.getParentComment().getId());
                if (parentNode != null) {
                    parentNode.getReplies().add(node);
                } else {
                    roots.add(node);
                }
            }
        }

        return pruneDeletedLeafBranches(roots);
    }

    private List<CommentResponse> pruneDeletedLeafBranches(List<CommentResponse> nodes) {
        List<CommentResponse> visible = new ArrayList<>();
        for (CommentResponse node : nodes) {
            List<CommentResponse> visibleReplies = pruneDeletedLeafBranches(node.getReplies());
            node.setReplies(visibleReplies);
            if (!node.isDeleted() || !visibleReplies.isEmpty()) {
                visible.add(node);
            }
        }
        return visible;
    }

    private CommentResponse toResponse(TicketComment comment, User currentUser) {
        if (comment.isDeleted()) {
            return CommentResponse.builder()
                    .id(comment.getId())
                    .ticketId(comment.getTicket().getId())
                    .parentCommentId(comment.getParentComment() != null ? comment.getParentComment().getId() : null)
                    .authorId(null)
                    .authorUsername("Deleted User")
                    .authorRole(null)
                    .content(DELETED_COMMENT_PLACEHOLDER)
                    .edited(false)
                    .deleted(true)
                    .canEdit(false)
                    .canDelete(false)
                    .canReply(false)
                    .createdAt(comment.getCreatedAt())
                    .updatedAt(comment.getUpdatedAt())
                    .replies(new ArrayList<>())
                    .build();
        }

        boolean canModify = canModifyComment(comment, currentUser);
        return CommentResponse.builder()
                .id(comment.getId())
                .ticketId(comment.getTicket().getId())
                .parentCommentId(comment.getParentComment() != null ? comment.getParentComment().getId() : null)
                .authorId(comment.getAuthor().getId())
                .authorUsername(comment.getAuthor().getUsername())
                .authorRole(comment.getAuthor().getRole().name())
                .content(comment.getContent())
                .edited(comment.getUpdatedAt() != null)
                .deleted(false)
                .canEdit(canModify)
                .canDelete(canModify)
                .canReply(true)
                .createdAt(comment.getCreatedAt())
                .updatedAt(comment.getUpdatedAt())
                .replies(new ArrayList<>())
                .build();
    }
}
