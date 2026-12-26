
package com.runtimerangers.ticketresolutionengine.service;
import org.springframework.security.access.prepost.PreAuthorize;
import com.runtimerangers.ticketresolutionengine.exception.*;
import com.runtimerangers.ticketresolutionengine.dto.request.CreateTicketRequest;
import com.runtimerangers.ticketresolutionengine.dto.request.UpdateTicketRequest;
import com.runtimerangers.ticketresolutionengine.dto.response.TicketResponse;
import com.runtimerangers.ticketresolutionengine.dto.response.SolvedTicketResponse;
import com.runtimerangers.ticketresolutionengine.entity.Ticket;
import com.runtimerangers.ticketresolutionengine.entity.User;
import com.runtimerangers.ticketresolutionengine.entity.TicketCategory;
import com.runtimerangers.ticketresolutionengine.enums.Priority;
import com.runtimerangers.ticketresolutionengine.enums.Role;
import com.runtimerangers.ticketresolutionengine.enums.TicketStatus;
import com.runtimerangers.ticketresolutionengine.mapper.TicketMapper;
import com.runtimerangers.ticketresolutionengine.repository.TicketRepository;
import com.runtimerangers.ticketresolutionengine.repository.UserRepository;
import com.runtimerangers.ticketresolutionengine.repository.TicketCategoryRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;
import com.runtimerangers.ticketresolutionengine.dto.request.RelatedTicketsRequest;
import java.util.List;

@Service
public class TicketService {

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public TicketResponse changeCategory(Long ticketId, RelatedTicketsRequest request) {
        Ticket ticket = findTicket(ticketId);
        TicketCategory category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category not found"));
        ticket.setCategory(category);
        return ticketMapper.toResponse(ticketRepository.save(ticket));
    }

    private final TicketRepository ticketRepository;

    private final UserRepository userRepository;

    private final TicketCategoryRepository categoryRepository;

    private final TicketMapper ticketMapper;

    private final AgentSelectionService agentSelectionService;
    // Constructor Injection

    public TicketService(
            TicketRepository ticketRepository,
            UserRepository userRepository,
            TicketCategoryRepository categoryRepository,
            TicketMapper ticketMapper,
            AgentSelectionService agentSelectionService) {

        this.ticketRepository = ticketRepository;
        this.userRepository = userRepository;
        this.categoryRepository = categoryRepository;
        this.ticketMapper = ticketMapper;
        this.agentSelectionService = agentSelectionService;
    }


    // 1. CREATE TICKET

    @Transactional
    public TicketResponse createTicket(
            CreateTicketRequest request,
            String currentUserEmail) {

        User creator = getUserByEmail(currentUserEmail);

        if (creator.getRole() != Role.USER) {
            throw new ForbiddenException("Only employees can create tickets");
        }

        TicketCategory category = categoryRepository
                .findById(request.categoryId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Category not found"));

        Ticket ticket = new Ticket(
                request.title(),
                request.description(),
                category,
                request.priority(),
                creator
        );

        ticket.setTicketCode("IT-" + UUID.randomUUID());

        ticket.setStatus(TicketStatus.OPEN);

        AgentSelectionResult selectionResult =
                agentSelectionService.selectAgent(category.getRequiredSkill());

        if (selectionResult.isSuccessful()) {
            ticket.setAssignedAgent(selectionResult.selectedAgent());
            ticket.setStatus(TicketStatus.ASSIGNED);
        }

        Ticket savedTicket = ticketRepository.save(ticket);

        return ticketMapper.toResponse(
                savedTicket,
                selectionResult.failureReason()
        );
    }


    // 2. GET ALL TICKETS - ADMIN

    @Transactional(readOnly = true)
    public Page<TicketResponse> getAllTickets(
            String currentUserEmail,
            Pageable pageable) {

        User currentUser = getUserByEmail(currentUserEmail);

        checkAdmin(currentUser);

        return ticketRepository
                .findAll(pageable)
                .map(ticketMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public Page<SolvedTicketResponse> getSolvedTickets(String currentUserEmail, RelatedTicketsRequest request, Pageable pageable) {
        checkAdmin(getUserByEmail(currentUserEmail));
        return getSolvedTickets(request, pageable);
    }

    // Shared within the service layer; the HTTP entry point above checks admin access.
    @Transactional(readOnly = true)
    Page<SolvedTicketResponse> getSolvedTickets(RelatedTicketsRequest request, Pageable pageable) {
        return ticketRepository.findSolvedTickets(
                request.categoryId(), List.of(TicketStatus.RESOLVED, TicketStatus.CLOSED), pageable)
                .map(ticket -> new SolvedTicketResponse(ticket.getId(), ticket.getTicketCode(),
                        ticket.getTitle(), ticket.getDescription(), ticket.getCategory().getName(),
                        ticket.getResolution(), ticket.getStatus()));
    }


    // 3. GET MY TICKETS - EMPLOYEE

    @Transactional(readOnly = true)
    public Page<TicketResponse> getMyTickets(
            String currentUserEmail,
            Pageable pageable) {

        User currentUser = getUserByEmail(currentUserEmail);

        if (currentUser.getRole() != Role.USER) {
            throw new ForbiddenException("This endpoint is available only to employees"
            );
        }

        return ticketRepository
                .findByCreatedBy_IdOrderByCreatedAtDesc(
                        currentUser.getId(),
                        pageable
                )
                .map(ticketMapper::toResponse);
    }


    // 4. GET TICKET BY ID

    @Transactional(readOnly = true)
    public TicketResponse getTicketById(
            Long ticketId,
            String currentUserEmail) {

        User currentUser = getUserByEmail(currentUserEmail);

        Ticket ticket = findTicket(ticketId);

        checkViewPermission(ticket, currentUser);

        return ticketMapper.toResponse(ticket);
    }


    // 5. UPDATE TICKET

    @Transactional
    public TicketResponse updateTicket(
            Long ticketId,
            UpdateTicketRequest request,
            String currentUserEmail) {

        User currentUser = getUserByEmail(currentUserEmail);

        Ticket ticket = findTicket(ticketId);

        // Only the original employee can edit their ticket
        if (!ticket.getCreatedBy().getId()
                .equals(currentUser.getId())
                || currentUser.getRole() != Role.USER) {

            throw new ForbiddenException("You cannot update this ticket"
            );
        }

        // Only OPEN and unassigned tickets can be edited
        if (ticket.getStatus() != TicketStatus.OPEN
                || ticket.getAssignedAgent() != null) {

            throw new ConflictException("Only OPEN and unassigned tickets can be updated"
            );
        }

        TicketCategory category = categoryRepository
                .findById(request.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category not found"
                ));

        ticket.setTitle(request.title());
        ticket.setDescription(request.description());
        ticket.setCategory(category);
        ticket.setPriority(request.priority());

        Ticket updatedTicket = ticketRepository.save(ticket);

        return ticketMapper.toResponse(updatedTicket);
    }


    // 6. DELETE TICKET

    @Transactional
    public void deleteTicket(
            Long ticketId,
            String currentUserEmail) {

        User currentUser = getUserByEmail(currentUserEmail);

        Ticket ticket = findTicket(ticketId);

        boolean owner =
                ticket.getCreatedBy().getId()
                        .equals(currentUser.getId());

        boolean admin =
                currentUser.getRole() == Role.ADMIN;

        if (!owner && !admin) {
            throw new ForbiddenException("You cannot delete this ticket"
            );
        }

        if (ticket.getStatus() != TicketStatus.OPEN
                || ticket.getAssignedAgent() != null) {

            throw new ConflictException("Only OPEN and unassigned tickets can be deleted"
            );
        }

        ticketRepository.delete(ticket);
    }


    // HELPER METHODS


    private User getUserByEmail(String email) {

        return userRepository.findByEmail(email)
                .orElseThrow(() -> new UnauthorizedException("Authenticated user not found"
                ));
    }


    private Ticket findTicket(Long ticketId) {

        return ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found"
                ));
    }


    private void checkAdmin(User user) {

        if (user.getRole() != Role.ADMIN) {
            throw new ForbiddenException("Admin permission required"
            );
        }
    }


    private void checkViewPermission(
            Ticket ticket,
            User user) {

        boolean admin = user.getRole() == Role.ADMIN;

        boolean owner = ticket.getCreatedBy()
                .getId()
                .equals(user.getId());

        boolean assignedAgent =
                ticket.getAssignedAgent() != null
                        && ticket.getAssignedAgent()
                        .getId()
                        .equals(user.getId());

        if (!admin && !owner && !assignedAgent) {

            throw new ForbiddenException("You are not allowed to view this ticket"
            );
        }
    }

}
