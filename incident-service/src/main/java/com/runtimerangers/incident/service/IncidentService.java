package com.runtimerangers.incident.service;

import com.runtimerangers.incident.dto.*;
import com.runtimerangers.incident.entity.Incident;
import com.runtimerangers.incident.enums.*;
import com.runtimerangers.incident.repository.*;
import com.runtimerangers.incident.security.IncidentPrincipal;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class IncidentService {
    private final IncidentRepository incidents;
    private final ApplicationServiceRepository catalog;
    private final ActivityRecorder activities;

    @Transactional
    public IncidentResponse create(CreateIncidentRequest request, Authentication auth) {
        long creator = userId(auth);
        if (!hasRole(auth, "ROLE_ADMIN")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Administrator access required.");
        }
        var service = catalog.findForIncidentCreation(request.applicationServiceId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application service not found."));
        if (!service.getActive()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select an active application service.");
        }
        var incident = incidents.save(new Incident("INC-" + UUID.randomUUID(), request.title().strip(),
                request.description().strip(), service, request.severity(), creator));
        activities.record(incident, creator, ActivityType.CREATED, "Incident created.");
        return IncidentResponse.from(incident);
    }

    public IncidentPage list(Authentication auth, IncidentStatus status, IncidentSeverity severity,
                             Long serviceId, Long assignee, int page, int size) {
        Long viewer = responderScope(auth);
        var result = incidents.search(status, severity, serviceId, assignee, viewer, PageRequest.of(page, size));
        return new IncidentPage(result.map(IncidentResponse::from).getContent(), page, size, result.getTotalElements());
    }

    public IncidentResponse detail(Authentication auth, long id) {
        Long viewer = responderScope(auth);
        var incident = viewer == null ? incidents.findById(id) : incidents.findByIdAndAssignedResponderId(id, viewer);
        return incident.map(IncidentResponse::from)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Incident not found."));
    }

    private Long responderScope(Authentication auth) {
        long id = userId(auth);
        if (hasRole(auth, "ROLE_ADMIN")) return null;
        if (hasRole(auth, "ROLE_AGENT")) return id;
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Incident access requires an admin or agent.");
    }

    private long userId(Authentication auth) {
        if (auth == null || !auth.isAuthenticated() || !(auth.getPrincipal() instanceof IncidentPrincipal principal)
                || principal.userId() <= 0) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "A verified user identity is required.");
        }
        return principal.userId();
    }

    private boolean hasRole(Authentication auth, String role) {
        return auth.getAuthorities().stream().anyMatch(a -> role.equals(a.getAuthority()));
    }
}
