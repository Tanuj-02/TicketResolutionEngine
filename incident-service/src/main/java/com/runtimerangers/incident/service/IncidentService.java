package com.runtimerangers.incident.service;

import com.runtimerangers.incident.dto.response.IncidentResponse;
import com.runtimerangers.incident.dto.response.PageResponse;
import com.runtimerangers.incident.entity.Incident;
import com.runtimerangers.incident.enums.ActivityType;
import com.runtimerangers.incident.enums.IncidentStatus;
import com.runtimerangers.incident.repository.IncidentRepository;
import com.runtimerangers.incident.security.CurrentUser;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class IncidentService {

    private static final int MAX_ACTIVITY_MESSAGE_LENGTH = 1000;

    private final IncidentRepository incidentRepository;
    private final AgentVerificationClient agentVerificationClient;
    private final ActivityRecorder activityRecorder;
    private final CurrentUser currentUser;

    public IncidentService(
            IncidentRepository incidentRepository,
            AgentVerificationClient agentVerificationClient,
            ActivityRecorder activityRecorder,
            CurrentUser currentUser) {
        this.incidentRepository = incidentRepository;
        this.agentVerificationClient = agentVerificationClient;
        this.activityRecorder = activityRecorder;
        this.currentUser = currentUser;
    }

    @Transactional
    public void assignIncident(Long incidentId, Long agentId) {

        Incident incident = incidentRepository.findById(incidentId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Incident not found"));

        agentVerificationClient.verifyAgent(agentId);

        boolean alreadyAssigned = incident.getAssignedResponderId() != null;

        incident.assign(agentId);

        ActivityType activityType = alreadyAssigned
                ? ActivityType.REASSIGNED
                : ActivityType.ASSIGNED;

        activityRecorder.record(
                incident,
                currentUser.getUserId(),
                activityType,
                "Incident assigned to agent ID: " + agentId
        );

        incidentRepository.save(incident);
    }

    @Transactional(readOnly = true)
    public PageResponse<IncidentResponse> getAssignedIncidents(Pageable pageable) {
        Long responderId = currentUser.getUserId();

        Page<IncidentResponse> page = incidentRepository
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

        activityRecorder.record(
                incident,
                responderId,
                ActivityType.ACKNOWLEDGED,
                "Incident acknowledged"
        );

        incidentRepository.save(incident);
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

        activityRecorder.record(
                incident,
                responderId,
                ActivityType.INVESTIGATION_STARTED,
                "Investigation started"
        );

        incidentRepository.save(incident);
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

        activityRecorder.record(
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

        activityRecorder.record(
                incident,
                responderId,
                ActivityType.RESOLVED,
                activityMessage
        );

        incidentRepository.save(incident);
        return IncidentResponse.from(incident);
    }

    private Incident getAssignedIncidentForResponder(Long incidentId, Long responderId) {
        Incident incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Incident not found"));

        if (!responderId.equals(incident.getAssignedResponderId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Incident not found");
        }

        return incident;
    }

}
