package com.runtimerangers.incident.controller;

import com.runtimerangers.incident.dto.CreateIncidentRequest;
import com.runtimerangers.incident.dto.IncidentPage;
import com.runtimerangers.incident.dto.IncidentResponse;
import com.runtimerangers.incident.dto.request.AssignIncidentRequest;
import com.runtimerangers.incident.dto.request.IncidentAssignmentRequest;
import com.runtimerangers.incident.dto.request.SeverityUpdateRequest;
import com.runtimerangers.incident.enums.IncidentSeverity;
import com.runtimerangers.incident.enums.IncidentStatus;
import com.runtimerangers.incident.service.IncidentAssignmentService;
import com.runtimerangers.incident.service.IncidentClosureService;
import com.runtimerangers.incident.service.IncidentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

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

    @PutMapping("/{incidentId}/assign")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<String> assignIncident(
            @PathVariable Long incidentId,
            @Valid @RequestBody AssignIncidentRequest request) {
        incidents.assignIncident(incidentId, request.getAgentId());
        return ResponseEntity.ok("Incident assigned successfully");
    }
}