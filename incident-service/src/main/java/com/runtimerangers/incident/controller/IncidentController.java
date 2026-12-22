
package com.runtimerangers.incident.controller;

import com.runtimerangers.incident.dto.request.AssignIncidentRequest;
import com.runtimerangers.incident.service.IncidentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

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
            @PathVariable @Positive(message = "Incident ID must be positive") Long incidentId,
            @Valid @RequestBody AssignIncidentRequest request) {

        incidentService.assignIncident(
                incidentId,
                request.getAgentId()
        );

        return ResponseEntity.ok("Incident assigned successfully");
    }
}
