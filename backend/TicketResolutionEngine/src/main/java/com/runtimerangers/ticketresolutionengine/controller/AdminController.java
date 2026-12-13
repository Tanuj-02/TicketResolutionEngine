package com.runtimerangers.ticketresolutionengine.controller;

import com.runtimerangers.ticketresolutionengine.dto.request.UpdateUserRoleRequest;

import com.runtimerangers.ticketresolutionengine.dto.response.UserRoleResponse;

import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.Operation;


import com.runtimerangers.ticketresolutionengine.dto.request.AssignmentRequest;
import com.runtimerangers.ticketresolutionengine.dto.response.AgentTicketResponse;
import com.runtimerangers.ticketresolutionengine.service.AdminService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Administration")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    @PatchMapping("/users/{userId}/role")
    @Operation(summary = "Change any user's role (ADMIN)")
    public ResponseEntity<UserRoleResponse> updateUserRole(
            @PathVariable Long userId,
            @Valid @RequestBody UpdateUserRoleRequest request) {
        return ResponseEntity.ok(adminService.updateUserRole(userId, request));
    }

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    // Assign ticket to agent
    @PutMapping("/tickets/assign")
    @Operation(summary = "Assign a ticket to an enabled agent (ADMIN)")
    public ResponseEntity<AgentTicketResponse> assignTicket(
            @Valid @RequestBody AssignmentRequest request) {

        AgentTicketResponse response =
                adminService.assignTicket(request);

        return ResponseEntity.ok(response);
    }
}
