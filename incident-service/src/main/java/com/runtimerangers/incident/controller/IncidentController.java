package com.runtimerangers.incident.controller;

import com.runtimerangers.incident.dto.request.AddNoteRequest;
import com.runtimerangers.incident.dto.request.ResolveIncidentRequest;
import com.runtimerangers.incident.dto.response.IncidentResponse;
import com.runtimerangers.incident.dto.response.IncidentSummaryResponse;
import com.runtimerangers.incident.dto.response.PageResponse;
import jakarta.persistence.OptimisticLockException;
import java.util.Map;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.server.ResponseStatusException;
import com.runtimerangers.incident.dto.CreateIncidentRequest;
import com.runtimerangers.incident.dto.IncidentPage;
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
import jakarta.validation.constraints.Positive;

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
    public com.runtimerangers.incident.dto.IncidentResponse create(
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
    @GetMapping("/summary")
    public ResponseEntity<PageResponse<IncidentSummaryResponse>> summary(

            Authentication auth,

            @RequestParam(required = false)
            IncidentStatus status,

            @RequestParam(required = false)
            IncidentSeverity severity,

            @RequestParam(required = false)
            @Positive Long applicationServiceId,

            @RequestParam(required = false)
            @Positive Long assignedResponderId,

            @RequestParam(defaultValue = "0")
            @Min(0) int page,

            @RequestParam(defaultValue = "20")
            @Min(1) @Max(100) int size

    ) {

        return ResponseEntity.ok(
                incidents.summary(
                        auth,
                        status,
                        severity,
                        applicationServiceId,
                        assignedResponderId,
                        page,
                        size
                )
        );
    }

    @GetMapping("/{id}")
    public com.runtimerangers.incident.dto.IncidentResponse detail(@PathVariable @Positive long id, Authentication auth) {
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
        assignmentService.assign(incidentId, request.getAgentId());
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
                incidents.getAssignedIncidents(pageable));
    }

    @PostMapping("/{incidentId}/acknowledge")
    @PreAuthorize("hasRole('AGENT')")
    public ResponseEntity<IncidentResponse> acknowledgeIncident(
            @PathVariable Long incidentId) {

        return ResponseEntity.ok(
                incidents.acknowledgeIncident(incidentId));
    }

    @PostMapping("/{incidentId}/investigate")
    @PreAuthorize("hasRole('AGENT')")
    public ResponseEntity<IncidentResponse> investigateIncident(
            @PathVariable Long incidentId) {

        return ResponseEntity.ok(
                incidents.investigateIncident(incidentId));
    }

    @PostMapping("/{incidentId}/notes")
    @PreAuthorize("hasRole('AGENT')")
    public ResponseEntity<IncidentResponse> addInvestigationNote(
            @PathVariable Long incidentId,
            @Valid @RequestBody AddNoteRequest request) {

        return ResponseEntity.ok(
                incidents.addInvestigationNote(incidentId, request.note()));
    }

    @PostMapping("/{incidentId}/resolve")
    @PreAuthorize("hasRole('AGENT')")
    public ResponseEntity<IncidentResponse> resolveIncident(
            @PathVariable Long incidentId,
            @Valid @RequestBody ResolveIncidentRequest request) {

        return ResponseEntity.ok(
                incidents.resolveIncident(incidentId, request.resolution()));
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
