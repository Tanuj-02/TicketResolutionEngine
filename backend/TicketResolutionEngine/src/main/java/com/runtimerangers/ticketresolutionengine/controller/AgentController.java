package com.runtimerangers.ticketresolutionengine.controller;

import com.runtimerangers.ticketresolutionengine.dto.request.ResolutionRequest;
import com.runtimerangers.ticketresolutionengine.dto.request.StatusUpdateRequest;
import com.runtimerangers.ticketresolutionengine.dto.response.AgentTicketResponse;
import com.runtimerangers.ticketresolutionengine.service.AgentService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/agents")
public class AgentController {

    private final AgentService agentService;

    public AgentController(AgentService agentService) {
        this.agentService = agentService;
    }

    // GET /api/agents/{agentId}/tickets
    @GetMapping("/{agentId}/tickets")
    public ResponseEntity<List<AgentTicketResponse>> getAssignedTickets(
            @PathVariable Long agentId) {

        return ResponseEntity.ok(
                agentService.getAssignedTickets(agentId)
        );
    }

    // PATCH /api/agents/{agentId}/tickets/{ticketId}/status
    @PatchMapping("/{agentId}/tickets/{ticketId}/status")
    public ResponseEntity<AgentTicketResponse> updateStatus(
            @PathVariable Long agentId,
            @PathVariable Long ticketId,
            @Valid @RequestBody StatusUpdateRequest request) {

        return ResponseEntity.ok(
                agentService.updateStatus(agentId, ticketId, request)
        );
    }

    // PUT /api/agents/{agentId}/tickets/{ticketId}/resolution
    @PutMapping("/{agentId}/tickets/{ticketId}/resolution")
    public ResponseEntity<AgentTicketResponse> provideResolution(
            @PathVariable Long agentId,
            @PathVariable Long ticketId,
            @Valid @RequestBody ResolutionRequest request) {

        return ResponseEntity.ok(
                agentService.provideResolution(
                        agentId, ticketId, request
                )
        );
    }
}

