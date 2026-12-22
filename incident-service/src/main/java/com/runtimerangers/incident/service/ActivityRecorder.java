package com.runtimerangers.incident.service;

import com.runtimerangers.incident.entity.*;
import com.runtimerangers.incident.enums.ActivityType;
import com.runtimerangers.incident.repository.IncidentActivityRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ActivityRecorder {
    private final IncidentActivityRepository activities;

    public ActivityRecorder(IncidentActivityRepository activities) {
        this.activities = activities;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void record(Incident incident, Long actorUserId, ActivityType type, String message) {
        activities.save(new IncidentActivity(incident, actorUserId, type, message));
    }
}
