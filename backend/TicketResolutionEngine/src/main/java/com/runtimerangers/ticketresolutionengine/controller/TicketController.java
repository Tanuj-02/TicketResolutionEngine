package com.runtimerangers.ticketresolutionengine.controller;

import com.runtimerangers.ticketresolutionengine.dto.request.CreateTicketRequest;
import com.runtimerangers.ticketresolutionengine.dto.response.CategorySummaryResponse;
import com.runtimerangers.ticketresolutionengine.dto.response.TicketResponse;
import com.runtimerangers.ticketresolutionengine.service.TicketService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Validated
@RestController
@RequestMapping("/api/tickets")
@RequiredArgsConstructor
@Tag(name = "Tickets", description = "Ticket creation and retrieval endpoints")
@SecurityRequirement(name = "bearerAuth")
public class TicketController {

    private final TicketService ticketService;

    @PostMapping
    @Operation(summary = "Create a new support ticket")
    public ResponseEntity<TicketResponse> createTicket(
            @Valid @RequestBody CreateTicketRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ticketService.createTicket(request, authentication.getName()));
    }

    @GetMapping
    @Operation(summary = "List tickets accessible to the authenticated user")
    public ResponseEntity<List<TicketResponse>> getVisibleTickets(Authentication authentication) {
        return ResponseEntity.ok(ticketService.getVisibleTickets(authentication.getName()));
    }

    @GetMapping("/categories")
    @Operation(summary = "List available ticket categories")
    public ResponseEntity<List<CategorySummaryResponse>> getCategories() {
        return ResponseEntity.ok(ticketService.getCategories());
    }

    @GetMapping("/{ticketId}")
    @Operation(summary = "Get ticket details by ID")
    public ResponseEntity<TicketResponse> getTicketById(
            @PathVariable @Positive(message = "Ticket ID must be positive") Long ticketId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(ticketService.getTicketById(ticketId, authentication.getName()));
    }
}
