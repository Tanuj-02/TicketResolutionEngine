package com.runtimerangers.incident.controller;

import com.runtimerangers.incident.dto.request.AddNoteRequest;
import com.runtimerangers.incident.dto.request.AssignIncidentRequest;
import com.runtimerangers.incident.dto.request.ResolveIncidentRequest;
import com.runtimerangers.incident.dto.response.IncidentResponse;
import com.runtimerangers.incident.dto.response.PageResponse;
import com.runtimerangers.incident.service.IncidentService;
import jakarta.persistence.OptimisticLockException;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestController
@RequestMapping("/api/incidents")
public class IncidentController {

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

    @GetMapping("/assigned-to-me")
    @PreAuthorize("hasRole('AGENT')")
    public ResponseEntity<PageResponse<IncidentResponse>> getAssignedIncidents(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page must be >= 0 and size must be between 1 and 100"
            );
        }

        Pageable pageable = PageRequest.of(page, size);

        return ResponseEntity.ok(
                incidentService.getAssignedIncidents(pageable));
    }

    @PostMapping("/{incidentId}/acknowledge")
    @PreAuthorize("hasRole('AGENT')")
    public ResponseEntity<IncidentResponse> acknowledgeIncident(
            @PathVariable Long incidentId) {

        return ResponseEntity.ok(
                incidentService.acknowledgeIncident(incidentId));
    }

    @PostMapping("/{incidentId}/investigate")
    @PreAuthorize("hasRole('AGENT')")
    public ResponseEntity<IncidentResponse> investigateIncident(
            @PathVariable Long incidentId) {

        return ResponseEntity.ok(
                incidentService.investigateIncident(incidentId));
    }

    @PostMapping("/{incidentId}/notes")
    @PreAuthorize("hasRole('AGENT')")
    public ResponseEntity<IncidentResponse> addInvestigationNote(
            @PathVariable Long incidentId,
            @Valid @RequestBody AddNoteRequest request) {

        return ResponseEntity.ok(
                incidentService.addInvestigationNote(incidentId, request.note()));
    }

    @PostMapping("/{incidentId}/resolve")
    @PreAuthorize("hasRole('AGENT')")
    public ResponseEntity<IncidentResponse> resolveIncident(
            @PathVariable Long incidentId,
            @Valid @RequestBody ResolveIncidentRequest request) {

        return ResponseEntity.ok(
                incidentService.resolveIncident(incidentId, request.resolution()));
    }

    @ExceptionHandler({ObjectOptimisticLockingFailureException.class, OptimisticLockException.class})
    public ResponseEntity<Map<String, Object>> handleOptimisticLockConflict() {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                "status", HttpStatus.CONFLICT.value(),
                "error", HttpStatus.CONFLICT.getReasonPhrase(),
                "message", "Incident was modified by another request. Refresh and try again."
        ));
    }

}
