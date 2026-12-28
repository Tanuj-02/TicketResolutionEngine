package com.runtimerangers.sla.controller;

import com.runtimerangers.sla.dto.response.TicketSlaResponse;
import com.runtimerangers.sla.exception.BadRequestException;
import com.runtimerangers.sla.service.TicketSlaAccessService;
import com.runtimerangers.sla.service.TicketSlaService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/sla/tickets")
@RequiredArgsConstructor
public class TicketSlaController {

    private final TicketSlaAccessService ticketSlaAccessService;
    private final TicketSlaService ticketSlaService;

    @GetMapping("/{ticketId}")
    public ResponseEntity<TicketSlaResponse> getTicketSla(
            @PathVariable Long ticketId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        if (ticketId == null || ticketId <= 0) {
            throw new BadRequestException("Ticket ID must be a positive number.");
        }

        ticketSlaAccessService.verifyCanReadTicketSla(ticketId, jwt);
        return ResponseEntity.ok(ticketSlaService.getTicketSla(ticketId));
    }
}
