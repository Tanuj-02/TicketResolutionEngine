package com.runtimerangers.ticketresolutionengine.controller;

import com.runtimerangers.ticketresolutionengine.dto.request.AssignmentRequest;
import com.runtimerangers.ticketresolutionengine.dto.response.AgentTicketResponse;
import com.runtimerangers.ticketresolutionengine.service.AdminService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    // Assign ticket to agent
    @PutMapping("/tickets/assign")
    public ResponseEntity<AgentTicketResponse> assignTicket(
            @Valid @RequestBody AssignmentRequest request) {

        AgentTicketResponse response =
                adminService.assignTicket(request);

        return ResponseEntity.ok(response);
    }
}