
package com.runtimerangers.ticketresolutionengine.controller;

import com.runtimerangers.ticketresolutionengine.dto.request.CreateTicketRequest;
import com.runtimerangers.ticketresolutionengine.dto.request.UpdateTicketRequest;

import com.runtimerangers.ticketresolutionengine.dto.response.TicketResponse;

import com.runtimerangers.ticketresolutionengine.service.TicketService;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.security.core.Authentication;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/tickets")
public class TicketController {

    private final TicketService ticketService;


    // Constructor Injection

    public TicketController(TicketService ticketService) {
        this.ticketService = ticketService;
    }


    // 1. CREATE TICKET
    // POST /api/tickets

    @PostMapping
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


    // 4. GET TICKET BY ID
    // GET /api/tickets/{ticketId}

    @GetMapping("/{ticketId}")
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

            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "User is not authenticated"
            );
        }

        return authentication.getName();
    }

}
