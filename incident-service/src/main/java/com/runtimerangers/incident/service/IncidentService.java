
package com.runtimerangers.incident.service;

import com.runtimerangers.incident.entity.Incident;
import com.runtimerangers.incident.enums.ActivityType;
import com.runtimerangers.incident.exception.ResourceNotFoundException;
import com.runtimerangers.incident.repository.IncidentRepository;
import com.runtimerangers.incident.security.CurrentUser;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

@Service
public class IncidentService {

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
                        new ResourceNotFoundException("Incident not found"));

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
}
