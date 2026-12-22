
package com.runtimerangers.incident.controller;

import com.runtimerangers.incident.dto.request.IncidentAssignmentRequest;
import com.runtimerangers.incident.dto.request.SeverityUpdateRequest;
import com.runtimerangers.incident.service.IncidentAssignmentService;
import com.runtimerangers.incident.service.IncidentClosureService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import com.runtimerangers.incident.dto.request.AssignIncidentRequest;
import com.runtimerangers.incident.service.IncidentService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/incidents")
public class IncidentController {

    private final IncidentAssignmentService assignmentService;
    private final IncidentClosureService closureService;

    public IncidentController(
            IncidentAssignmentService assignmentService,
            IncidentClosureService closureService) {
        this.assignmentService = assignmentService;
        this.closureService = closureService;
    }

    @PatchMapping("/{id}/assignment")
    public ResponseEntity<Void> assignIncident(
            @PathVariable Long id,
            @Valid @RequestBody IncidentAssignmentRequest request) {

        assignmentService.assign(id, request);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/severity")
    public ResponseEntity<Void> updateSeverity(
            @PathVariable Long id,
            @Valid @RequestBody SeverityUpdateRequest request) {

        assignmentService.updateSeverity(id, request);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/close")
    public ResponseEntity<Void> closeIncident(@PathVariable Long id) {

        closureService.closeIncident(id);
        return ResponseEntity.noContent().build();
    private final IncidentService incidentService;

    public IncidentController(IncidentService incidentService) {
        this.incidentService = incidentService;
    }

    @PutMapping("/{incidentId}/assign")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<String> assignIncident(
            @PathVariable Long incidentId,
            @Valid @RequestBody AssignIncidentRequest request) {

        incidentService.assignIncident(
                incidentId,
                request.getAgentId()
        );

        return ResponseEntity.ok("Incident assigned successfully");
    }
}
