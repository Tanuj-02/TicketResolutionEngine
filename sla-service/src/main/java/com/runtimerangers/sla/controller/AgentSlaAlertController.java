package com.runtimerangers.sla.controller;

import com.runtimerangers.sla.client.TicketAccessClient;
import com.runtimerangers.sla.client.TicketAccessClient.AssignedTicketRef;
import com.runtimerangers.sla.dto.response.AgentSlaAlertPageResponse;
import com.runtimerangers.sla.service.AgentSlaAlertService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/**
 * Exposes SLA warning and breach alerts strictly scoped to tickets assigned
 * to the authenticated agent. Agent identity is derived solely from the
 * validated bearer JWT; client-supplied agent IDs are never accepted.
 */
@RestController
@RequestMapping("/api/sla/agents")
@PreAuthorize("hasRole('AGENT')")
@RequiredArgsConstructor
public class AgentSlaAlertController {

    private final TicketAccessClient ticketAccessClient;
    private final AgentSlaAlertService agentSlaAlertService;

    @GetMapping("/me/alerts")
    public ResponseEntity<AgentSlaAlertPageResponse> getMyAlerts(
            @AuthenticationPrincipal Jwt jwt
    ) {
        if (jwt == null || !(jwt.getClaim("userId") instanceof Number userIdNumber)) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication is required or the JWT is invalid."
            );
        }

        long agentId = userIdNumber.longValue();
        List<AssignedTicketRef> assignedTickets = ticketAccessClient
                .getAssignedTicketsForCurrentAgent(jwt.getTokenValue())
                .stream()
                .filter(ticket -> ticket != null
                        && ticket.assignedAgentId() != null
                        && ticket.assignedAgentId() == agentId)
                .toList();

        return ResponseEntity.ok(agentSlaAlertService.getAlerts(assignedTickets));
    }
}
