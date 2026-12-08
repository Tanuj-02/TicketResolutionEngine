package com.runtimerangers.ticketresolutionengine.service;

import com.runtimerangers.ticketresolutionengine.dto.request.CreateCommentRequest;
import com.runtimerangers.ticketresolutionengine.dto.request.UpdateCommentRequest;
import com.runtimerangers.ticketresolutionengine.dto.response.CommentResponse;
import com.runtimerangers.ticketresolutionengine.dto.response.DeleteCommentResponse;
import com.runtimerangers.ticketresolutionengine.dto.response.TicketCommentsResponse;
import com.runtimerangers.ticketresolutionengine.entity.Ticket;
import com.runtimerangers.ticketresolutionengine.entity.TicketCategory;
import com.runtimerangers.ticketresolutionengine.entity.TicketComment;
import com.runtimerangers.ticketresolutionengine.entity.User;
import com.runtimerangers.ticketresolutionengine.enums.Priority;
import com.runtimerangers.ticketresolutionengine.enums.Role;
import com.runtimerangers.ticketresolutionengine.enums.TicketStatus;
import com.runtimerangers.ticketresolutionengine.exception.BadRequestException;
import com.runtimerangers.ticketresolutionengine.exception.InvalidTicketOperationException;
import com.runtimerangers.ticketresolutionengine.exception.ResourceNotFoundException;
import com.runtimerangers.ticketresolutionengine.exception.UnauthorizedOperationException;
import com.runtimerangers.ticketresolutionengine.repository.TicketCommentRepository;
import com.runtimerangers.ticketresolutionengine.repository.TicketRepository;
import com.runtimerangers.ticketresolutionengine.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TicketCommentServiceTest {

    @Mock
    private TicketCommentRepository ticketCommentRepository;

    @Mock
    private TicketRepository ticketRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private TicketCommentService ticketCommentService;

    private User employeeOwner;
    private User otherEmployee;
    private User assignedAgent;
    private User unassignedAgent;
    private User adminUser;
    private Ticket ticket;
    private Ticket otherTicket;

    @BeforeEach
    void setUp() {
        employeeOwner = User.builder()
                .id(1L)
                .username("ankit_kumar")
                .email("ankit@company.com")
                .password("encoded")
                .role(Role.USER)
                .enabled(true)
                .build();

        otherEmployee = User.builder()
                .id(2L)
                .username("other_emp")
                .email("other@company.com")
                .password("encoded")
                .role(Role.USER)
                .enabled(true)
                .build();

        assignedAgent = User.builder()
                .id(3L)
                .username("agent_rahul")
                .email("rahul@company.com")
                .password("encoded")
                .role(Role.AGENT)
                .enabled(true)
                .build();

        unassignedAgent = User.builder()
                .id(4L)
                .username("agent_neha")
                .email("neha@company.com")
                .password("encoded")
                .role(Role.AGENT)
                .enabled(true)
                .build();

        adminUser = User.builder()
                .id(5L)
                .username("admin_user")
                .email("admin@company.com")
                .password("encoded")
                .role(Role.ADMIN)
                .enabled(true)
                .build();

        TicketCategory category = TicketCategory.builder()
                .id(1L)
                .name("Network & Wi-Fi")
                .build();

        ticket = new Ticket();
        ticket.setId(100L);
        ticket.setTicketCode("TICKET-1001");
        ticket.setTitle("Unable to connect to Wi-Fi");
        ticket.setDescription("My laptop cannot connect to the office Wi-Fi.");
        ticket.setCategory(category);
        ticket.setPriority(Priority.HIGH);
        ticket.setStatus(TicketStatus.IN_PROGRESS);
        ticket.setCreatedBy(employeeOwner);
        ticket.setAssignedAgent(assignedAgent);

        otherTicket = new Ticket();
        otherTicket.setId(200L);
        otherTicket.setTicketCode("TICKET-2001");
        otherTicket.setTitle("VPN issue");
        otherTicket.setDescription("VPN drops frequently");
        otherTicket.setCategory(category);
        otherTicket.setPriority(Priority.MEDIUM);
        otherTicket.setStatus(TicketStatus.OPEN);
        otherTicket.setCreatedBy(otherEmployee);
    }

    @Test
    void addComment_shouldTrimContentAndSaveSuccessfullyForTicketOwner() {
        when(userRepository.findByEmail(employeeOwner.getEmail())).thenReturn(Optional.of(employeeOwner));
        when(ticketRepository.findWithDetailsById(100L)).thenReturn(Optional.of(ticket));
        when(ticketCommentRepository.save(any(TicketComment.class))).thenAnswer(invocation -> {
            TicketComment saved = invocation.getArgument(0);
            saved.setId(10L);
            saved.setCreatedAt(LocalDateTime.now());
            return saved;
        });

        CreateCommentRequest request = CreateCommentRequest.builder()
                .content("   The Wi-Fi issue is still occurring.   ")
                .build();

        CommentResponse response = ticketCommentService.addComment(100L, request, employeeOwner.getEmail());

        assertEquals(10L, response.getId());
        assertEquals("The Wi-Fi issue is still occurring.", response.getContent());
        assertEquals("ankit_kumar", response.getAuthorUsername());
        assertEquals("USER", response.getAuthorRole());
        assertTrue(response.isCanEdit());
        assertTrue(response.isCanDelete());
        assertFalse(response.isEdited());
        verify(ticketCommentRepository).save(any(TicketComment.class));
    }

    @Test
    void addComment_shouldAllowAssignedAgentAndAdmin() {
        when(userRepository.findByEmail(assignedAgent.getEmail())).thenReturn(Optional.of(assignedAgent));
        when(userRepository.findByEmail(adminUser.getEmail())).thenReturn(Optional.of(adminUser));
        when(ticketRepository.findWithDetailsById(100L)).thenReturn(Optional.of(ticket));
        when(ticketCommentRepository.save(any(TicketComment.class))).thenAnswer(invocation -> {
            TicketComment saved = invocation.getArgument(0);
            saved.setId(11L);
            saved.setCreatedAt(LocalDateTime.now());
            return saved;
        });

        CommentResponse agentResponse = ticketCommentService.addComment(
                100L,
                CreateCommentRequest.builder().content("Restarting router").build(),
                assignedAgent.getEmail()
        );
        assertEquals("AGENT", agentResponse.getAuthorRole());

        CommentResponse adminResponse = ticketCommentService.addComment(
                100L,
                CreateCommentRequest.builder().content("Escalating priority").build(),
                adminUser.getEmail()
        );
        assertEquals("ADMIN", adminResponse.getAuthorRole());
    }

    @Test
    void addComment_shouldRejectOtherEmployeeAndUnassignedAgent() {
        when(userRepository.findByEmail(otherEmployee.getEmail())).thenReturn(Optional.of(otherEmployee));
        when(userRepository.findByEmail(unassignedAgent.getEmail())).thenReturn(Optional.of(unassignedAgent));
        when(ticketRepository.findWithDetailsById(100L)).thenReturn(Optional.of(ticket));

        CreateCommentRequest req = CreateCommentRequest.builder().content("Trying to comment").build();

        assertThrows(UnauthorizedOperationException.class,
                () -> ticketCommentService.addComment(100L, req, otherEmployee.getEmail()));
        assertThrows(UnauthorizedOperationException.class,
                () -> ticketCommentService.addComment(100L, req, unassignedAgent.getEmail()));
        verify(ticketCommentRepository, never()).save(any());
    }

    @Test
    void addComment_shouldRejectBlankOrOverlengthContent() {
        when(userRepository.findByEmail(employeeOwner.getEmail())).thenReturn(Optional.of(employeeOwner));
        when(ticketRepository.findWithDetailsById(100L)).thenReturn(Optional.of(ticket));

        CreateCommentRequest blankReq = CreateCommentRequest.builder().content("   \n\t  ").build();
        assertThrows(BadRequestException.class,
                () -> ticketCommentService.addComment(100L, blankReq, employeeOwner.getEmail()));

        String overLimit = "a".repeat(2001);
        CreateCommentRequest longReq = CreateCommentRequest.builder().content(overLimit).build();
        assertThrows(BadRequestException.class,
                () -> ticketCommentService.addComment(100L, longReq, employeeOwner.getEmail()));
    }

    @Test
    void addComment_shouldThrowResourceNotFoundForMissingTicket() {
        when(userRepository.findByEmail(employeeOwner.getEmail())).thenReturn(Optional.of(employeeOwner));
        when(ticketRepository.findWithDetailsById(999L)).thenReturn(Optional.empty());

        CreateCommentRequest req = CreateCommentRequest.builder().content("Hello").build();
        assertThrows(ResourceNotFoundException.class,
                () -> ticketCommentService.addComment(999L, req, employeeOwner.getEmail()));
    }

    @Test
    void replyToComment_shouldCreateNestedReplyAndPreventCrossTicketReply() {
        TicketComment sameTicketParent = TicketComment.builder()
                .id(10L)
                .ticket(ticket)
                .author(employeeOwner)
                .content("Initial issue")
                .deleted(false)
                .createdAt(LocalDateTime.now())
                .build();

        TicketComment otherTicketParent = TicketComment.builder()
                .id(20L)
                .ticket(otherTicket)
                .author(otherEmployee)
                .content("Other ticket comment")
                .deleted(false)
                .createdAt(LocalDateTime.now())
                .build();

        when(userRepository.findByEmail(assignedAgent.getEmail())).thenReturn(Optional.of(assignedAgent));
        when(ticketRepository.findWithDetailsById(100L)).thenReturn(Optional.of(ticket));
        when(ticketCommentRepository.findById(10L)).thenReturn(Optional.of(sameTicketParent));
        when(ticketCommentRepository.findById(20L)).thenReturn(Optional.of(otherTicketParent));
        when(ticketCommentRepository.findById(999L)).thenReturn(Optional.empty());
        when(ticketCommentRepository.save(any(TicketComment.class))).thenAnswer(invocation -> {
            TicketComment saved = invocation.getArgument(0);
            saved.setId(15L);
            saved.setCreatedAt(LocalDateTime.now());
            return saved;
        });

        CreateCommentRequest replyReq = CreateCommentRequest.builder()
                .content("Please restart your network adapter.")
                .build();

        CommentResponse reply = ticketCommentService.replyToComment(100L, 10L, replyReq, assignedAgent.getEmail());
        assertEquals(10L, reply.getParentCommentId());
        assertEquals("Please restart your network adapter.", reply.getContent());

        assertThrows(InvalidTicketOperationException.class,
                () -> ticketCommentService.replyToComment(100L, 20L, replyReq, assignedAgent.getEmail()));

        assertThrows(ResourceNotFoundException.class,
                () -> ticketCommentService.replyToComment(100L, 999L, replyReq, assignedAgent.getEmail()));
    }

    @Test
    void getTicketComments_shouldBuildTreePreserveDeletedParentWithRepliesAndPruneDeletedLeaves() {
        LocalDateTime t1 = LocalDateTime.of(2026, 12, 8, 10, 0);
        LocalDateTime t2 = LocalDateTime.of(2026, 12, 8, 10, 5);
        LocalDateTime t3 = LocalDateTime.of(2026, 12, 8, 10, 10);

        TicketComment deletedParent = TicketComment.builder()
                .id(1L)
                .ticket(ticket)
                .author(employeeOwner)
                .content("Original sensitive text")
                .deleted(true)
                .createdAt(t1)
                .build();

        TicketComment activeReply = TicketComment.builder()
                .id(2L)
                .ticket(ticket)
                .author(assignedAgent)
                .parentComment(deletedParent)
                .content("Reply to deleted parent")
                .deleted(false)
                .createdAt(t2)
                .build();

        TicketComment deletedLeaf = TicketComment.builder()
                .id(3L)
                .ticket(ticket)
                .author(employeeOwner)
                .content("Deleted leaf")
                .deleted(true)
                .createdAt(t3)
                .build();

        when(userRepository.findByEmail(employeeOwner.getEmail())).thenReturn(Optional.of(employeeOwner));
        when(ticketRepository.findWithDetailsById(100L)).thenReturn(Optional.of(ticket));
        when(ticketCommentRepository.findAllByTicketIdWithAuthorAndParent(100L))
                .thenReturn(List.of(deletedParent, activeReply, deletedLeaf));
        when(ticketCommentRepository.countByTicketIdAndDeletedFalse(100L)).thenReturn(1L);

        TicketCommentsResponse response = ticketCommentService.getTicketComments(
                100L, employeeOwner.getEmail(), 0, 20
        );

        assertEquals(1L, response.getTotalComments());
        assertEquals(1, response.getComments().size());
        CommentResponse parentNode = response.getComments().get(0);
        assertTrue(parentNode.isDeleted());
        assertEquals(TicketCommentService.DELETED_COMMENT_PLACEHOLDER, parentNode.getContent());
        assertNull(parentNode.getAuthorId());
        assertEquals(1, parentNode.getReplies().size());
        assertEquals("Reply to deleted parent", parentNode.getReplies().get(0).getContent());
    }

    @Test
    void updateComment_shouldPreserveCreatedAtAndPreventUnauthorizedEdits() {
        LocalDateTime createdTime = LocalDateTime.of(2026, 12, 8, 9, 0);
        TicketComment ownerComment = TicketComment.builder()
                .id(1L)
                .ticket(ticket)
                .author(employeeOwner)
                .content("Old text")
                .deleted(false)
                .createdAt(createdTime)
                .build();

        when(userRepository.findByEmail(employeeOwner.getEmail())).thenReturn(Optional.of(employeeOwner));
        when(userRepository.findByEmail(assignedAgent.getEmail())).thenReturn(Optional.of(assignedAgent));
        when(userRepository.findByEmail(adminUser.getEmail())).thenReturn(Optional.of(adminUser));
        when(ticketRepository.findWithDetailsById(100L)).thenReturn(Optional.of(ticket));
        when(ticketCommentRepository.findByIdAndTicketIdWithDetails(1L, 100L))
                .thenReturn(Optional.of(ownerComment));
        when(ticketCommentRepository.save(any(TicketComment.class))).thenAnswer(inv -> inv.getArgument(0));

        // Agent cannot edit employee's comment
        assertThrows(UnauthorizedOperationException.class,
                () -> ticketCommentService.updateComment(
                        100L, 1L, new UpdateCommentRequest("Agent edit"), assignedAgent.getEmail()
                ));

        // Owner can edit
        CommentResponse updated = ticketCommentService.updateComment(
                100L, 1L, new UpdateCommentRequest("  Updated text  "), employeeOwner.getEmail()
        );
        assertEquals("Updated text", updated.getContent());
        assertTrue(updated.isEdited());
        assertEquals(createdTime, updated.getCreatedAt());
        assertNotNull(updated.getUpdatedAt());

        // Admin can moderate/edit
        CommentResponse adminUpdated = ticketCommentService.updateComment(
                100L, 1L, new UpdateCommentRequest("Moderated by admin"), adminUser.getEmail()
        );
        assertEquals("Moderated by admin", adminUpdated.getContent());
    }

    @Test
    void deleteComment_shouldSoftDeleteOwnOrAdminAndPreventAgentDeletingOthers() {
        TicketComment ownerComment = TicketComment.builder()
                .id(1L)
                .ticket(ticket)
                .author(employeeOwner)
                .content("To delete")
                .deleted(false)
                .createdAt(LocalDateTime.now())
                .build();

        when(userRepository.findByEmail(employeeOwner.getEmail())).thenReturn(Optional.of(employeeOwner));
        when(userRepository.findByEmail(assignedAgent.getEmail())).thenReturn(Optional.of(assignedAgent));
        when(ticketRepository.findWithDetailsById(100L)).thenReturn(Optional.of(ticket));
        when(ticketCommentRepository.findByIdAndTicketIdWithDetails(1L, 100L))
                .thenReturn(Optional.of(ownerComment));
        when(ticketCommentRepository.save(any(TicketComment.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThrows(UnauthorizedOperationException.class,
                () -> ticketCommentService.deleteComment(100L, 1L, assignedAgent.getEmail()));

        DeleteCommentResponse deleted = ticketCommentService.deleteComment(100L, 1L, employeeOwner.getEmail());
        assertTrue(deleted.isDeleted());
        assertTrue(ownerComment.isDeleted());

        // Deleting already-deleted comment throws InvalidTicketOperationException (422)
        assertThrows(InvalidTicketOperationException.class,
                () -> ticketCommentService.deleteComment(100L, 1L, employeeOwner.getEmail()));
    }
}
