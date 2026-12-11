
package com.runtimerangers.ticketresolutionengine.controller;
import org.springframework.security.access.prepost.PreAuthorize;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Hidden;
import com.runtimerangers.ticketresolutionengine.exception.*;
import org.springframework.http.HttpStatus;
import com.runtimerangers.ticketresolutionengine.dto.request.CreateTicketRequest;
import com.runtimerangers.ticketresolutionengine.dto.request.UpdateTicketRequest;
import com.runtimerangers.ticketresolutionengine.dto.response.TicketResponse;
import com.runtimerangers.ticketresolutionengine.service.TicketService;
import com.runtimerangers.ticketresolutionengine.service.TicketSuggestionService;
import com.runtimerangers.ticketresolutionengine.dto.response.TicketSuggestionResponse;
import com.runtimerangers.ticketresolutionengine.dto.response.SolvedTicketResponse;
import jakarta.validation.Valid;
import com.runtimerangers.ticketresolutionengine.dto.request.RelatedTicketsRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Tickets")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/tickets")
public class TicketController {

    @PatchMapping("/{ticketId}/category")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Move a ticket to the correct category (ADMIN)")
    public ResponseEntity<TicketResponse> changeCategory(
            @PathVariable Long ticketId, @Valid @RequestBody RelatedTicketsRequest request) {
        return ResponseEntity.ok(ticketService.changeCategory(ticketId, request));
    }

    private final TicketService ticketService;
    private final TicketSuggestionService ticketSuggestionService;


    // Constructor Injection

    public TicketController(TicketService ticketService, TicketSuggestionService ticketSuggestionService) {
        this.ticketService = ticketService;
        this.ticketSuggestionService = ticketSuggestionService;
    }


    // 1. CREATE TICKET
    // POST /api/tickets

    @PostMapping
    @Operation(summary = "Create an employee ticket")
    public ResponseEntity<TicketResponse> createTicket(

            @Valid @RequestBody CreateTicketRequest request,

            Authentication authentication) {

        TicketResponse response =
                ticketService.createTicket(
                        request,
                        getCurrentUserEmail(authentication)
                );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }


    // 2. GET MY TICKETS
    // GET /api/tickets/my

    @GetMapping("/my")
    @Operation(summary = "List your tickets (USER)")
    public ResponseEntity<Page<TicketResponse>> getMyTickets(

            Authentication authentication,

            @PageableDefault(
                    size = 10,
                    sort = "createdAt",
                    direction = Sort.Direction.DESC
            )
            Pageable pageable) {

        Page<TicketResponse> tickets =
                ticketService.getMyTickets(
                        getCurrentUserEmail(authentication),
                        pageable
                );

        return ResponseEntity.ok(tickets);
    }


    // 3. GET ALL TICKETS - ADMIN
    // GET /api/tickets

    @GetMapping
    @Operation(summary = "List all tickets (ADMIN)")
    public ResponseEntity<Page<TicketResponse>> getAllTickets(

            Authentication authentication,

            @PageableDefault(
                    size = 10,
                    sort = "createdAt",
                    direction = Sort.Direction.DESC
            )
            Pageable pageable) {

        Page<TicketResponse> tickets =
                ticketService.getAllTickets(
                        getCurrentUserEmail(authentication),
                        pageable
                );

        return ResponseEntity.ok(tickets);
    }

    @Hidden
    @RequestMapping(path = "/solved", method = RequestMethod.QUERY)
    public ResponseEntity<Page<SolvedTicketResponse>> getSolvedTickets(
            @Valid @RequestBody RelatedTicketsRequest request,
            Authentication authentication,
            @PageableDefault(size = 10, sort = "updatedAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return ResponseEntity.ok(ticketService.getSolvedTickets(
                getCurrentUserEmail(authentication), request, pageable));
    }

    @Hidden
    @RequestMapping(path = "/{ticketId}/suggestion", method = RequestMethod.QUERY)
    public ResponseEntity<TicketSuggestionResponse> getSuggestion(
            @PathVariable Long ticketId, Authentication authentication,
            @Valid @RequestBody RelatedTicketsRequest request) {
        return ResponseEntity.ok(ticketSuggestionService.suggest(
                ticketId, getCurrentUserEmail(authentication), request));
    }


    // 4. GET TICKET BY ID
    // GET /api/tickets/{ticketId}

    @GetMapping("/{ticketId}")
    @Operation(summary = "View a ticket you own or are assigned to (or ADMIN)")
    public ResponseEntity<TicketResponse> getTicketById(

            @PathVariable Long ticketId,

            Authentication authentication) {

        TicketResponse response =
                ticketService.getTicketById(
                        ticketId,
                        getCurrentUserEmail(authentication)
                );

        return ResponseEntity.ok(response);
    }


    // 5. UPDATE TICKET
    // PUT /api/tickets/{ticketId}

    @PutMapping("/{ticketId}")
    @Operation(summary = "Edit your open, unassigned ticket")
    public ResponseEntity<TicketResponse> updateTicket(

            @PathVariable Long ticketId,

            @Valid @RequestBody UpdateTicketRequest request,

            Authentication authentication) {

        TicketResponse response =
                ticketService.updateTicket(
                        ticketId,
                        request,
                        getCurrentUserEmail(authentication)
                );

        return ResponseEntity.ok(response);
    }


    // 6. DELETE TICKET
    // DELETE /api/tickets/{ticketId}

    @DeleteMapping("/{ticketId}")
    @Operation(summary = "Delete an open, unassigned ticket (owner or ADMIN)")
    public ResponseEntity<Void> deleteTicket(

            @PathVariable Long ticketId,

            Authentication authentication) {

        ticketService.deleteTicket(
                ticketId,
                getCurrentUserEmail(authentication)
        );

        return ResponseEntity.noContent().build();
    }


    // GET LOGGED-IN USER IDENTITY

    private String getCurrentUserEmail(
            Authentication authentication) {

        if (authentication == null
                || !authentication.isAuthenticated()) {

            throw new UnauthorizedException("User is not authenticated"
            );
        }

        return authentication.getName();
    }

}
