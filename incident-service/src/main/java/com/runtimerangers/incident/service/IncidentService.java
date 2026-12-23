package com.runtimerangers.incident.service;

import com.runtimerangers.incident.dto.response.IncidentResponse;
import com.runtimerangers.incident.dto.response.IncidentSummaryResponse;
import com.runtimerangers.incident.dto.response.PageResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.runtimerangers.incident.dto.CreateIncidentRequest;
import com.runtimerangers.incident.dto.IncidentPage;
import com.runtimerangers.incident.entity.Incident;
import com.runtimerangers.incident.enums.ActivityType;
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

    private static final int MAX_ACTIVITY_MESSAGE_LENGTH = 1000;

    private final IncidentRepository incidents;
    private final ApplicationServiceRepository catalog;
    private final ActivityRecorder activities;
    private final AgentVerificationClient agentVerificationClient;
    private final CurrentUser currentUser;

    @Transactional
    public com.runtimerangers.incident.dto.IncidentResponse create(CreateIncidentRequest request, Authentication auth) {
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
        return com.runtimerangers.incident.dto.IncidentResponse.from(incident);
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
                result.map(com.runtimerangers.incident.dto.IncidentResponse::from).getContent(),
                page,
                size,
                result.getTotalElements()
        );
    }

    public com.runtimerangers.incident.dto.IncidentResponse detail(Authentication auth, long id) {
        Long viewerId = responderScope(auth);

        Optional<Incident> incident = viewerId == null
                ? incidents.findById(id)
                : incidents.findByIdAndAssignedResponderId(id, viewerId);

        return incident.map(com.runtimerangers.incident.dto.IncidentResponse::from)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Incident not found."));
    }

    @Transactional
    public void assignIncident(Long incidentId, Long agentId) {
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

    @Transactional(readOnly = true)
    public PageResponse<IncidentResponse> getAssignedIncidents(Pageable pageable) {
        Long responderId = currentUser.getUserId();

        Page<IncidentResponse> page = incidents
                .findByAssignedResponderId(responderId, pageable)
                .map(IncidentResponse::from);

        return PageResponse.from(page);
    }

    @Transactional
    public IncidentResponse acknowledgeIncident(Long incidentId) {
        Long responderId = currentUser.getUserId();
        Incident incident = getAssignedIncidentForResponder(incidentId, responderId);

        try {
            incident.acknowledge();
        } catch (IllegalStateException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ex.getMessage());
        }

        activities.record(
                incident,
                responderId,
                ActivityType.ACKNOWLEDGED,
                "Incident acknowledged"
        );

        incidents.save(incident);
        return IncidentResponse.from(incident);
    }

    @Transactional
    public IncidentResponse investigateIncident(Long incidentId) {
        Long responderId = currentUser.getUserId();
        Incident incident = getAssignedIncidentForResponder(incidentId, responderId);

        try {
            incident.investigate();
        } catch (IllegalStateException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ex.getMessage());
        }

        activities.record(
                incident,
                responderId,
                ActivityType.INVESTIGATION_STARTED,
                "Investigation started"
        );

        incidents.save(incident);
        return IncidentResponse.from(incident);
    }

    @Transactional
    public IncidentResponse addInvestigationNote(Long incidentId, String note) {
        Long responderId = currentUser.getUserId();
        Incident incident = getAssignedIncidentForResponder(incidentId, responderId);

        if (incident.getStatus() != IncidentStatus.INVESTIGATING) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Notes can only be added during investigation"
            );
        }

        if (note == null || note.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Note cannot be blank");
        }

        String trimmedNote = note.trim();
        if (trimmedNote.length() > MAX_ACTIVITY_MESSAGE_LENGTH) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Note must be at most " + MAX_ACTIVITY_MESSAGE_LENGTH + " characters"
            );
        }

        activities.record(
                incident,
                responderId,
                ActivityType.NOTE_ADDED,
                trimmedNote
        );

        return IncidentResponse.from(incident);
    }

    @Transactional
    public IncidentResponse resolveIncident(Long incidentId, String resolution) {
        Long responderId = currentUser.getUserId();
        Incident incident = getAssignedIncidentForResponder(incidentId, responderId);

        try {
            incident.resolve(resolution);
        } catch (IllegalStateException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ex.getMessage());
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        }

        String activityMessage = "Incident resolved: " + incident.getResolution();
        if (activityMessage.length() > MAX_ACTIVITY_MESSAGE_LENGTH) {
            activityMessage = activityMessage.substring(0, MAX_ACTIVITY_MESSAGE_LENGTH - 3) + "...";
        }

        activities.record(
                incident,
                responderId,
                ActivityType.RESOLVED,
                activityMessage
        );

        incidents.save(incident);
        return IncidentResponse.from(incident);
    }

    private Incident getAssignedIncidentForResponder(Long incidentId, Long responderId) {
        Incident incident = incidents.findById(incidentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Incident not found"));

        if (!responderId.equals(incident.getAssignedResponderId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Incident not found");
        }

        return incident;
    }
    public PageResponse<IncidentSummaryResponse> summary(
            Authentication auth,
            IncidentStatus status,
            IncidentSeverity severity,
            Long applicationServiceId,
            Long assignedResponderId,
            int page,
            int size
    ) {

        Long viewerId = responderScope(auth);

        Page<IncidentSummaryResponse> result =
                incidents.searchSummary(
                        status,
                        severity,
                        applicationServiceId,
                        assignedResponderId,
                        viewerId,
                        PageRequest.of(page, size)
                );

        return PageResponse.from(result);
    }
}
