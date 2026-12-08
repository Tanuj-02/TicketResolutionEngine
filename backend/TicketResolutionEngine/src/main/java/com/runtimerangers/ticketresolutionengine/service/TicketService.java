package com.runtimerangers.ticketresolutionengine.service;

import com.runtimerangers.ticketresolutionengine.dto.request.CreateTicketRequest;
import com.runtimerangers.ticketresolutionengine.dto.response.CategorySummaryResponse;
import com.runtimerangers.ticketresolutionengine.dto.response.TicketResponse;
import com.runtimerangers.ticketresolutionengine.entity.Ticket;
import com.runtimerangers.ticketresolutionengine.entity.TicketCategory;
import com.runtimerangers.ticketresolutionengine.entity.User;
import com.runtimerangers.ticketresolutionengine.enums.Role;
import com.runtimerangers.ticketresolutionengine.enums.TicketStatus;
import com.runtimerangers.ticketresolutionengine.exception.ResourceNotFoundException;
import com.runtimerangers.ticketresolutionengine.exception.UnauthorizedOperationException;
import com.runtimerangers.ticketresolutionengine.mapper.TicketMapper;
import com.runtimerangers.ticketresolutionengine.repository.TicketCategoryRepository;
import com.runtimerangers.ticketresolutionengine.repository.TicketRepository;
import com.runtimerangers.ticketresolutionengine.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TicketService {

    private final TicketRepository ticketRepository;
    private final TicketCategoryRepository ticketCategoryRepository;
    private final UserRepository userRepository;
    private final TicketMapper ticketMapper;

    @Transactional
    public TicketResponse createTicket(CreateTicketRequest request, String userEmail) {
        User creator = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", userEmail));

        TicketCategory category = ticketCategoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category", "id", request.categoryId()));

        Ticket ticket = new Ticket();
        ticket.setTicketCode("TICKET-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        ticket.setTitle(request.title().trim());
        ticket.setDescription(request.description().trim());
        ticket.setCategory(category);
        ticket.setPriority(request.priority());
        ticket.setStatus(TicketStatus.OPEN);
        ticket.setCreatedBy(creator);

        Ticket saved = ticketRepository.save(ticket);
        return ticketMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<TicketResponse> getVisibleTickets(String userEmail) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", userEmail));

        List<Ticket> tickets = switch (user.getRole()) {
            case ADMIN -> ticketRepository.findAllByOrderByCreatedAtDesc();
            case AGENT -> ticketRepository.findByAssignedAgentIdOrderByCreatedAtDesc(user.getId());
            case USER -> ticketRepository.findByCreatedByIdOrderByCreatedAtDesc(user.getId());
        };

        return tickets.stream().map(ticketMapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public TicketResponse getTicketById(Long ticketId, String userEmail) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", userEmail));

        Ticket ticket = ticketRepository.findWithDetailsById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket", "id", ticketId));

        if (!canAccessTicket(ticket, user)) {
            throw new UnauthorizedOperationException("You do not have permission to view this ticket");
        }

        return ticketMapper.toResponse(ticket);
    }

    @Transactional(readOnly = true)
    public List<CategorySummaryResponse> getCategories() {
        return ticketCategoryRepository.findAll().stream()
                .map(c -> CategorySummaryResponse.builder()
                        .id(c.getId())
                        .name(c.getName())
                        .description(c.getDescription())
                        .build())
                .toList();
    }

    private boolean canAccessTicket(Ticket ticket, User user) {
        if (user.getRole() == Role.ADMIN) {
            return true;
        }
        if (user.getRole() == Role.AGENT) {
            return ticket.getAssignedAgent() != null
                    && ticket.getAssignedAgent().getId().equals(user.getId());
        }
        return ticket.getCreatedBy() != null
                && ticket.getCreatedBy().getId().equals(user.getId());
    }
}
