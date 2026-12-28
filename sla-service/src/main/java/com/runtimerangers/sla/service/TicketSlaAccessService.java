package com.runtimerangers.sla.service;

import com.runtimerangers.sla.client.TicketAccessClient;
import com.runtimerangers.sla.client.TicketAccessClient.TicketAccessInfo;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Enforces ticket SLA read authorization for the ticket owner, assigned agent,
 * or administrator using the authenticated JWT identity.
 */
@Service
@RequiredArgsConstructor
public class TicketSlaAccessService {

    private final TicketAccessClient ticketAccessClient;

    public void verifyCanReadTicketSla(Long ticketId, Jwt jwt) {
        if (jwt == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication is required or the JWT is invalid."
            );
        }

        Object userIdClaim = jwt.getClaim("userId");
        String role = jwt.getClaimAsString("role");
        if (!(userIdClaim instanceof Number userIdNumber) || role == null || role.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication is required or the JWT is invalid."
            );
        }

        long userId = userIdNumber.longValue();
        TicketAccessInfo ticket = ticketAccessClient.getTicketAccess(ticketId, jwt.getTokenValue());

        boolean isAdmin = "ADMIN".equalsIgnoreCase(role);
        boolean isOwner = ticket.createdById() != null && ticket.createdById() == userId;
        boolean isAssignedAgent = ticket.assignedAgentId() != null && ticket.assignedAgentId() == userId;

        if (!isAdmin && !isOwner && !isAssignedAgent) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You do not have permission to view SLA details for this ticket."
            );
        }
    }
}
