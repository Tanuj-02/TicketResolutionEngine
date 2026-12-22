package com.runtimerangers.incident.controller;

import com.runtimerangers.incident.dto.CreateIncidentRequest;
import com.runtimerangers.incident.dto.IncidentPage;
import com.runtimerangers.incident.dto.IncidentResponse;
import com.runtimerangers.incident.dto.request.AssignIncidentRequest;
import com.runtimerangers.incident.dto.response.ErrorResponse;
import com.runtimerangers.incident.dto.request.IncidentAssignmentRequest;
import com.runtimerangers.incident.dto.request.SeverityUpdateRequest;
import com.runtimerangers.incident.enums.IncidentSeverity;
import com.runtimerangers.incident.enums.IncidentStatus;
import com.runtimerangers.incident.service.IncidentAssignmentService;
import com.runtimerangers.incident.service.IncidentClosureService;
import com.runtimerangers.incident.service.IncidentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.MediaType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Incidents", description = "Incident assignment and management endpoints.")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/incidents")
@RequiredArgsConstructor
public class IncidentController {

    private final IncidentService incidents;
    private final IncidentAssignmentService assignmentService;
    private final IncidentClosureService closureService;

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public IncidentResponse create(
            @Valid @RequestBody CreateIncidentRequest request,
            Authentication auth) {
        return incidents.create(request, auth);
    }

    @GetMapping
    public IncidentPage list(
            Authentication auth,
            @RequestParam(required = false) IncidentStatus status,
            @RequestParam(required = false) IncidentSeverity severity,
            @RequestParam(required = false) @Positive Long applicationServiceId,
            @RequestParam(required = false) @Positive Long assignedResponderId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return incidents.list(
                auth, status, severity, applicationServiceId, assignedResponderId, page, size);
    }

    @GetMapping("/{id}")
    public IncidentResponse detail(@PathVariable @Positive long id, Authentication auth) {
        return incidents.detail(auth, id);
    }

    @PatchMapping("/{id}/assignment")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> updateAssignment(
            @PathVariable Long id,
            @Valid @RequestBody IncidentAssignmentRequest request) {
        assignmentService.assign(id, request);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/severity")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> updateSeverity(
            @PathVariable Long id,
            @Valid @RequestBody SeverityUpdateRequest request) {
        assignmentService.updateSeverity(id, request);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/close")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> closeIncident(@PathVariable Long id) {
        closureService.closeIncident(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(
            summary = "Assign an incident to an enabled agent",
            description = "Admin-only endpoint that verifies the target agent and assigns the incident.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Incident assigned successfully"),
            @ApiResponse(
                    responseCode = "400",
                    description = "Validation error or disabled agent",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(
                    responseCode = "401",
                    description = "Authentication required or JWT is invalid",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(
                    responseCode = "403",
                    description = "Administrator role required",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(
                    responseCode = "404",
                    description = "Incident or agent not found",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(
                    responseCode = "409",
                    description = "Concurrent modification conflict",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(
                    responseCode = "500",
                    description = "Unexpected server error",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(
                    responseCode = "503",
                    description = "Agent verification service unavailable",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PutMapping("/{incidentId}/assign")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<String> assignIncident(
            @Parameter(description = "Positive numeric incident ID", example = "10")
            @PathVariable @Positive(message = "Incident ID must be positive") Long incidentId,
            @Valid @RequestBody AssignIncidentRequest request) {
        incidents.assignIncident(incidentId, request.getAgentId());
        return ResponseEntity.ok("Incident assigned successfully");
    }
}