package com.runtimerangers.routing.controller;

import com.runtimerangers.routing.dto.request.AgentCapacityRequest;
import com.runtimerangers.routing.dto.request.AgentRoutingConfigurationRequest;
import com.runtimerangers.routing.dto.request.AgentShiftsRequest;
import com.runtimerangers.routing.dto.request.AgentSkillsRequest;
import com.runtimerangers.routing.dto.response.AgentCapacityResponse;
import com.runtimerangers.routing.dto.response.AgentRoutingConfigurationResponse;
import com.runtimerangers.routing.dto.response.AgentShiftsResponse;
import com.runtimerangers.routing.dto.response.AgentSkillsResponse;
import com.runtimerangers.routing.service.AgentRoutingConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@Validated
@RestController
@RequestMapping("/api/routing/agents")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Agent Routing Configuration", description = "Admin APIs to manage agent skills, shifts, capacities, and combined configuration")
@SecurityRequirement(name = "bearerAuth")
public class AgentRoutingConfigController {

    private final AgentRoutingConfigService agentRoutingConfigService;

    @PutMapping("/{agentId}/skills")
    @Operation(summary = "Replace assigned routing skills for an enabled agent (ADMIN)")
    public ResponseEntity<AgentSkillsResponse> replaceAgentSkills(
            @PathVariable @Positive(message = "Agent ID must be positive") Long agentId,
            @Valid @RequestBody AgentSkillsRequest request
    ) {
        return ResponseEntity.ok(agentRoutingConfigService.replaceAgentSkills(agentId, request));
    }

    @GetMapping("/{agentId}/skills")
    @Operation(summary = "Get assigned routing skills for an agent (ADMIN)")
    public ResponseEntity<AgentSkillsResponse> getAgentSkills(
            @PathVariable @Positive(message = "Agent ID must be positive") Long agentId
    ) {
        return ResponseEntity.ok(agentRoutingConfigService.getAgentSkills(agentId));
    }

    @PutMapping("/{agentId}/shift")
    @Operation(summary = "Save or replace UTC shift windows for an enabled agent (ADMIN)")
    public ResponseEntity<AgentShiftsResponse> replaceAgentShifts(
            @PathVariable @Positive(message = "Agent ID must be positive") Long agentId,
            @Valid @RequestBody AgentShiftsRequest request
    ) {
        return ResponseEntity.ok(agentRoutingConfigService.replaceAgentShifts(agentId, request));
    }

    @PutMapping("/{agentId}/capacity")
    @Operation(summary = "Save or update active ticket capacity for an enabled agent (ADMIN)")
    public ResponseEntity<AgentCapacityResponse> saveOrUpdateCapacity(
            @PathVariable @Positive(message = "Agent ID must be positive") Long agentId,
            @Valid @RequestBody AgentCapacityRequest request
    ) {
        return ResponseEntity.ok(agentRoutingConfigService.saveOrUpdateCapacity(agentId, request));
    }

    @GetMapping("/{agentId}/configuration")
    @Operation(summary = "Retrieve complete routing configuration for an agent (ADMIN)")
    public ResponseEntity<AgentRoutingConfigurationResponse> getAgentConfiguration(
            @PathVariable @Positive(message = "Agent ID must be positive") Long agentId
    ) {
        return ResponseEntity.ok(agentRoutingConfigService.getAgentConfiguration(agentId));
    }

    @PutMapping("/{agentId}/configuration")
    @Operation(summary = "Atomically save or update routing configuration for an enabled agent (ADMIN)")
    public ResponseEntity<AgentRoutingConfigurationResponse> updateAgentConfiguration(
            @PathVariable @Positive(message = "Agent ID must be positive") Long agentId,
            @Valid @RequestBody AgentRoutingConfigurationRequest request
    ) {
        return ResponseEntity.ok(agentRoutingConfigService.updateAgentConfiguration(agentId, request));
    }
}
