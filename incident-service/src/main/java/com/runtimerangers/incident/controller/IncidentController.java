package com.runtimerangers.incident.controller;

import com.runtimerangers.incident.dto.*;
import com.runtimerangers.incident.enums.*;
import com.runtimerangers.incident.service.IncidentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/incidents")
@RequiredArgsConstructor
public class IncidentController {
    private final IncidentService incidents;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public IncidentResponse create(@Valid @RequestBody CreateIncidentRequest request, Authentication auth) {
        return incidents.create(request, auth);
    }

    @GetMapping
    public IncidentPage list(Authentication auth, @RequestParam(required = false) IncidentStatus status,
            @RequestParam(required = false) IncidentSeverity severity,
            @RequestParam(required = false) @Positive Long applicationServiceId,
            @RequestParam(required = false) @Positive Long assignedResponderId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return incidents.list(auth, status, severity, applicationServiceId, assignedResponderId, page, size);
    }

    @GetMapping("/{id}")
    public IncidentResponse detail(@PathVariable @Positive long id, Authentication auth) {
        return incidents.detail(auth, id);
    }
}
