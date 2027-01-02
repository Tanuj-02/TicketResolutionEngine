package com.runtimerangers.ticketresolutionengine.controller;
import com.runtimerangers.ticketresolutionengine.dto.request.AgentWorkloadRequest;
import com.runtimerangers.ticketresolutionengine.dto.response.AgentWorkloadResponse;
import org.springframework.data.domain.Pageable;
import com.runtimerangers.ticketresolutionengine.dto.response.UserSummaryResponse;
import com.runtimerangers.ticketresolutionengine.enums.Role;
import org.springframework.data.domain.Page;
import org.springframework.data.web.PageableDefault;
import com.runtimerangers.ticketresolutionengine.dto.request.UpdateUserRoleRequest;
import com.runtimerangers.ticketresolutionengine.dto.response.UserRoleResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.Operation;
import com.runtimerangers.ticketresolutionengine.dto.request.AssignmentRequest;
import com.runtimerangers.ticketresolutionengine.dto.response.AgentTicketResponse;
import com.runtimerangers.ticketresolutionengine.dto.response.RoutingRetryResponse;
import com.runtimerangers.ticketresolutionengine.service.AdminService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.runtimerangers.ticketresolutionengine.dto.request.AgentCapacityUpdateRequest;

import java.util.List;

@Tag(name = "Administration")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    @GetMapping("/users")
    @Operation(summary = "Search users by name or email, optionally filtering role and enabled status (ADMIN)")
    public Page<UserSummaryResponse> getUsers(
            @RequestParam(defaultValue = "") String search,
            @RequestParam(required = false) Role role,
            @RequestParam(required = false) Boolean enabled,
            @PageableDefault(size = 10, sort = "username") Pageable pageable) {
        return adminService.getUsers(search, role, enabled, pageable);
    }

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

    @PostMapping("/tickets/{ticketId}/routing-retry")
    @Operation(summary = "Retry automatic routing for an OPEN, unassigned ticket (ADMIN)")
    public ResponseEntity<RoutingRetryResponse> retryRouting(
            @PathVariable Long ticketId) {

        return ResponseEntity.ok(adminService.retryRouting(ticketId));
    }
    @GetMapping("/agents/{agentId}/verify")
    @Operation(summary = "Verify that a user is an enabled agent (ADMIN)")
    public ResponseEntity<Void> verifyAgent(
            @PathVariable Long agentId) {

        adminService.verifyAgent(agentId);

        return ResponseEntity.noContent().build();
    }

    @GetMapping("/agents/workload")
    @Operation(summary = "Get active ticket workload for all enabled agents (ADMIN)")
    public ResponseEntity<List<AgentWorkloadResponse>> getAgentWorkload() {
        return ResponseEntity.ok(adminService.getAgentWorkload());
    }

    @PostMapping("/agents/workload/lookup")
    @Operation(summary = "Get active workload for specified enabled agent IDs (ADMIN)")
    public ResponseEntity<List<AgentWorkloadResponse>> getAgentWorkloadByIds(
            @Valid @RequestBody AgentWorkloadRequest request) {

        return ResponseEntity.ok(
                adminService.getAgentWorkloadByIds(request.agentIds())
        );
    }

    @PutMapping("/agents/{agentId}/capacity")
    @Operation(summary = "Update authoritative agent capacity (ADMIN)")
    public ResponseEntity<Void> updateAgentCapacity(
            @PathVariable Long agentId,
            @Valid @RequestBody AgentCapacityUpdateRequest request
    ) {
        adminService.updateAgentCapacity(agentId, request);
        return ResponseEntity.noContent().build();
    }
}
