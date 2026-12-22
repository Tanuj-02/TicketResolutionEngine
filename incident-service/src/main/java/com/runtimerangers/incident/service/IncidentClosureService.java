
package com.runtimerangers.incident.service;

import com.runtimerangers.incident.entity.Incident;
import com.runtimerangers.incident.enums.ActivityType;
import com.runtimerangers.incident.repository.IncidentRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class IncidentClosureService {

    private final IncidentRepository incidentRepository;
    private final ActivityRecorder activityRecorder;

    public IncidentClosureService(
            IncidentRepository incidentRepository,
            ActivityRecorder activityRecorder) {
        this.incidentRepository = incidentRepository;
        this.activityRecorder = activityRecorder;
    }

    @Transactional
    public void closeIncident(Long incidentId) {

        Incident incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Incident not found"
                ));

        try {
            incident.close();
        } catch (IllegalStateException ex) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    ex.getMessage()
            );
        }

        activityRecorder.record(
                incident,
                null,
                ActivityType.CLOSED,
                "Incident closed by administrator"
        );
    }
}
