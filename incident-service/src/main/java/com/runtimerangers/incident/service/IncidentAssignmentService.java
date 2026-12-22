
package com.runtimerangers.incident.service;

import com.runtimerangers.incident.dto.request.IncidentAssignmentRequest;
import com.runtimerangers.incident.dto.request.SeverityUpdateRequest;
import com.runtimerangers.incident.entity.Incident;
import com.runtimerangers.incident.enums.ActivityType;
import com.runtimerangers.incident.repository.IncidentRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class IncidentAssignmentService {

    private final IncidentRepository incidentRepository;
    private final ActivityRecorder activityRecorder;

    public IncidentAssignmentService(
            IncidentRepository incidentRepository,
            ActivityRecorder activityRecorder) {
        this.incidentRepository = incidentRepository;
        this.activityRecorder = activityRecorder;
    }

    // Assign or reassign an incident
    @Transactional
    public void assign(Long incidentId, IncidentAssignmentRequest request) {

        Incident incident = getIncident(incidentId);

        Long previousResponderId = incident.getAssignedResponderId();
        Long newResponderId = request.assignedResponderId();

        try {
            incident.assign(newResponderId);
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
                        ? "Incident assigned to responder ID: " + newResponderId
                        : "Incident reassigned from responder ID: "
                        + previousResponderId + " to responder ID: "
                        + newResponderId;

        activityRecorder.record(
                incident, null, activityType, message);
    }

    // Update incident severity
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
                null,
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
