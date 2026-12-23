
package com.runtimerangers.incident.service;

import com.runtimerangers.incident.dto.request.IncidentAssignmentRequest;
import com.runtimerangers.incident.dto.request.SeverityUpdateRequest;
import com.runtimerangers.incident.entity.Incident;
import com.runtimerangers.incident.enums.ActivityType;
import com.runtimerangers.incident.repository.IncidentRepository;
import com.runtimerangers.incident.security.CurrentUser;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class IncidentAssignmentService {

    private final IncidentRepository incidentRepository;
    private final ActivityRecorder activityRecorder;
    private final CurrentUser currentUser;
    private final AgentVerificationClient agentVerificationClient;

    // PATCH endpoint delegates to the common assignment operation
    @Transactional
    public void assign(Long incidentId, IncidentAssignmentRequest request) {
        assign(incidentId, request.assignedResponderId());
    }

    // Common operation used by both PATCH and PUT
    @Transactional
    public void assign(Long incidentId, Long agentId) {

        // Verify that the agent exists and is enabled
        agentVerificationClient.verifyAgent(agentId);

        Incident incident = getIncident(incidentId);

        Long previousResponderId = incident.getAssignedResponderId();

        try {
            incident.assign(agentId);
        } catch (IllegalStateException ex) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, ex.getMessage());
        }

        ActivityType activityType =
                previousResponderId == null
                        ? ActivityType.ASSIGNED
                        : ActivityType.REASSIGNED;

        String message =
                previousResponderId == null
                        ? "Incident assigned to responder ID: " + agentId
                        : "Incident reassigned from responder ID: "
                        + previousResponderId + " to responder ID: "
                        + agentId;

        activityRecorder.record(
                incident,
                currentUser.getUserId(),
                activityType,
                message
        );
    }

    @Transactional
    public void updateSeverity(
            Long incidentId,
            SeverityUpdateRequest request) {

        Incident incident = getIncident(incidentId);

        try {
            incident.changeSeverity(request.severity());
        } catch (IllegalStateException ex) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, ex.getMessage());
        }

        activityRecorder.record(
                incident,
                currentUser.getUserId(),
                ActivityType.SEVERITY_CHANGED,
                "Incident severity changed to: " + request.severity()
        );
    }

    private Incident getIncident(Long incidentId) {
        return incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Incident not found"
                ));
    }
}
