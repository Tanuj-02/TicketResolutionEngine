package com.runtimerangers.incident.service;

import com.runtimerangers.incident.dto.CreateIncidentRequest;
import com.runtimerangers.incident.dto.IncidentPage;
import com.runtimerangers.incident.dto.IncidentResponse;
import com.runtimerangers.incident.entity.Incident;
import com.runtimerangers.incident.enums.ActivityType;
import com.runtimerangers.incident.exception.ResourceNotFoundException;
import com.runtimerangers.incident.enums.IncidentSeverity;
import com.runtimerangers.incident.enums.IncidentStatus;
import com.runtimerangers.incident.repository.ApplicationServiceRepository;
import com.runtimerangers.incident.repository.IncidentRepository;
import com.runtimerangers.incident.security.CurrentUser;
import java.util.Optional;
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
    private final AgentVerificationClient agentVerificationClient;
    private final CurrentUser currentUser;

    @Transactional
    public IncidentResponse create(CreateIncidentRequest request, Authentication auth) {
        if (!hasRole(auth, "ROLE_ADMIN")) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Administrator access required.");
        }

        long creatorId = currentUser.getUserId();

        var applicationService = catalog.findForIncidentCreation(request.applicationServiceId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Application service not found."));

        if (!applicationService.getActive()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Select an active application service.");
        }

        Incident incident = new Incident(
                "INC-" + UUID.randomUUID(),
                request.title().strip(),
                request.description().strip(),
                applicationService,
                request.severity(),
                creatorId
        );

        incidents.save(incident);
        activities.record(incident, creatorId, ActivityType.CREATED, "Incident created.");
        return IncidentResponse.from(incident);
    }

    public IncidentPage list(
            Authentication auth,
            IncidentStatus status,
            IncidentSeverity severity,
            Long serviceId,
            Long assignee,
            int page,
            int size) {

        Long viewerId = responderScope(auth);

        var result = incidents.search(
                status, severity, serviceId, assignee, viewerId, PageRequest.of(page, size));

        return new IncidentPage(
                result.map(IncidentResponse::from).getContent(),
                page,
                size,
                result.getTotalElements()
        );
    }

    public IncidentResponse detail(Authentication auth, long id) {
        Long viewerId = responderScope(auth);

        Optional<Incident> incident = viewerId == null
                ? incidents.findById(id)
                : incidents.findByIdAndAssignedResponderId(id, viewerId);

        return incident.map(IncidentResponse::from)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Incident not found."));
    }

    @Transactional
    public void assignIncident(Long incidentId, Long agentId) {

        Incident incident = incidentRepository.findById(incidentId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Incident not found"));
        Incident incident = incidents.findById(incidentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Incident not found."));

        agentVerificationClient.verifyAgent(agentId);

        ActivityType activityType = incident.getAssignedResponderId() == null
                ? ActivityType.ASSIGNED
                : ActivityType.REASSIGNED;

        try {
            incident.assign(agentId);
        } catch (IllegalStateException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ex.getMessage(), ex);
        }

        activities.record(
                incident,
                currentUser.getUserId(),
                activityType,
                "Incident assigned to agent ID: " + agentId
        );
    }

    private Long responderScope(Authentication auth) {
        if (hasRole(auth, "ROLE_ADMIN")) {
            return null;
        }

        if (hasRole(auth, "ROLE_AGENT")) {
            return currentUser.getUserId();
        }

        throw new ResponseStatusException(
                HttpStatus.FORBIDDEN, "Incident access requires an admin or agent.");
    }

    private boolean hasRole(Authentication auth, String role) {
        return auth != null
                && auth.isAuthenticated()
                && auth.getAuthorities().stream()
                        .anyMatch(authority -> role.equals(authority.getAuthority()));
    }
}