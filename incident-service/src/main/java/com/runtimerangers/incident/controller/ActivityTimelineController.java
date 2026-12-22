package com.runtimerangers.incident.controller;

import com.runtimerangers.incident.dto.response.ActivityTimelineResponse;
import com.runtimerangers.incident.service.ActivityTimelineService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/incidents")
public class ActivityTimelineController {

    private final ActivityTimelineService timelineService;

    public ActivityTimelineController(ActivityTimelineService timelineService) {
        this.timelineService = timelineService;
    }

    @GetMapping("/{incidentId}/activities")
    @PreAuthorize("hasAnyRole('ADMIN', 'AGENT')")
    public ResponseEntity<ActivityTimelineResponse> getIncidentActivities(
            @PathVariable @Positive(message = "Incident ID must be positive") Long incidentId,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "Page must be 0 or greater") int page,
            @RequestParam(defaultValue = "20")
            @Min(value = 1, message = "Size must be at least 1")
            @Max(value = 100, message = "Size cannot exceed 100") int size,
            @RequestParam(required = false, defaultValue = "occurredAt,desc") String sort) {

        return ResponseEntity.ok(timelineService.getTimeline(incidentId, page, size, sort));
    }
}
