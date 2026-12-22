package com.runtimerangers.incident.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.runtimerangers.incident.dto.response.ActivityItemResponse;
import com.runtimerangers.incident.dto.response.ActivityTimelineResponse;
import com.runtimerangers.incident.enums.ActivityType;
import com.runtimerangers.incident.exception.ForbiddenOperationException;
import com.runtimerangers.incident.exception.GlobalExceptionHandler;
import com.runtimerangers.incident.exception.InvalidRequestException;
import com.runtimerangers.incident.exception.ResourceNotFoundException;
import com.runtimerangers.incident.service.ActivityTimelineService;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class ActivityTimelineControllerTest {

    private ActivityTimelineService timelineService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        timelineService = mock(ActivityTimelineService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new ActivityTimelineController(timelineService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void returnsPaginatedActivities() throws Exception {
        ActivityItemResponse item = new ActivityItemResponse(
                1L, 10L, 101L, ActivityType.CREATED, "Incident created", Instant.parse("2026-12-22T10:30:00Z"));
        ActivityTimelineResponse response = new ActivityTimelineResponse(List.of(item), 0, 10, 1L, 1);

        when(timelineService.getTimeline(10L, 0, 10, "occurredAt,desc")).thenReturn(response);

        mockMvc.perform(get("/api/incidents/10/activities")
                        .param("page", "0")
                        .param("size", "10")
                        .param("sort", "occurredAt,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(1))
                .andExpect(jsonPath("$.content[0].incidentId").value(10))
                .andExpect(jsonPath("$.content[0].actorUserId").value(101))
                .andExpect(jsonPath("$.content[0].type").value("CREATED"))
                .andExpect(jsonPath("$.content[0].message").value("Incident created"))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1));
    }

    @Test
    void returns404WhenIncidentMissing() throws Exception {
        when(timelineService.getTimeline(999L, 0, 20, "occurredAt,desc"))
                .thenThrow(new ResourceNotFoundException("Incident not found"));

        mockMvc.perform(get("/api/incidents/999/activities"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Incident not found"));
    }

    @Test
    void returns403WhenAccessForbidden() throws Exception {
        when(timelineService.getTimeline(10L, 0, 20, "occurredAt,desc"))
                .thenThrow(new ForbiddenOperationException("You do not have permission to view activities for this incident."));

        mockMvc.perform(get("/api/incidents/10/activities"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("FORBIDDEN"));
    }

    @Test
    void returns400ForInvalidPaginationOrSort() throws Exception {
        mockMvc.perform(get("/api/incidents/0/activities"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors.incidentId").value("Incident ID must be positive"));

        mockMvc.perform(get("/api/incidents/10/activities").param("size", "150"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors.size").value("Size cannot exceed 100"));

        when(timelineService.getTimeline(10L, 0, 20, "secret,asc"))
                .thenThrow(new InvalidRequestException("Unsupported sort field 'secret'. Allowed fields: occurredAt, id."));

        mockMvc.perform(get("/api/incidents/10/activities").param("sort", "secret,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"));
    }
}
