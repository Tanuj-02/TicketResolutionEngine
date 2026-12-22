package com.runtimerangers.incident.controller;

import com.runtimerangers.incident.dto.response.ActivityTimelineResponse;
import com.runtimerangers.incident.dto.response.ErrorResponse;
import com.runtimerangers.incident.service.ActivityTimelineService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Incident Activity Timeline", description = "Paginated chronological audit trail for incidents.")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/incidents")
public class ActivityTimelineController {

    private final ActivityTimelineService timelineService;

    public ActivityTimelineController(ActivityTimelineService timelineService) {
        this.timelineService = timelineService;
    }

    @Operation(
            summary = "Get paginated incident activity timeline",
            description = "Returns activities recorded for the specified incident. "
                    + "Administrators can view any incident; agents can only view incidents assigned to them. "
                    + "Results are sorted deterministically by occurredAt and id.")
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Activity timeline retrieved successfully",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = ActivityTimelineResponse.class),
                            examples = @ExampleObject(
                                    name = "TimelineExample",
                                    value = """
                                            {
                                              "content": [
                                                {
                                                  "id": 2,
                                                  "incidentId": 10,
                                                  "actorUserId": 102,
                                                  "type": "ASSIGNED",
                                                  "message": "Incident assigned to agent ID: 202",
                                                  "occurredAt": "2026-12-22T10:35:00Z"
                                                },
                                                {
                                                  "id": 1,
                                                  "incidentId": 10,
                                                  "actorUserId": 101,
                                                  "type": "CREATED",
                                                  "message": "Incident created",
                                                  "occurredAt": "2026-12-22T10:30:00Z"
                                                }
                                              ],
                                              "page": 0,
                                              "size": 20,
                                              "totalElements": 2,
                                              "totalPages": 1
                                            }
                                            """))),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid incident ID, pagination parameter, or sort expression",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = ErrorResponse.class),
                            examples = @ExampleObject(
                                    name = "ValidationError",
                                    value = """
                                            {
                                              "timestamp": "2026-12-22T10:30:00Z",
                                              "status": 400,
                                              "error": "VALIDATION_FAILED",
                                              "message": "Request validation failed",
                                              "path": "/api/incidents/10/activities",
                                              "fieldErrors": {
                                                "size": "Size cannot exceed 100"
                                              }
                                            }
                                            """))),
            @ApiResponse(
                    responseCode = "401",
                    description = "Authentication required or JWT is invalid",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(
                    responseCode = "403",
                    description = "User lacks permission to view this incident timeline",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(
                    responseCode = "404",
                    description = "Incident not found",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = ErrorResponse.class),
                            examples = @ExampleObject(
                                    name = "NotFound",
                                    value = """
                                            {
                                              "timestamp": "2026-12-22T10:30:00Z",
                                              "status": 404,
                                              "error": "NOT_FOUND",
                                              "message": "Incident not found",
                                              "path": "/api/incidents/999/activities"
                                            }
                                            """))),
            @ApiResponse(
                    responseCode = "409",
                    description = "Conflict error format reference for concurrent incident updates",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = ErrorResponse.class),
                            examples = @ExampleObject(
                                    name = "ConcurrentUpdate",
                                    value = """
                                            {
                                              "timestamp": "2026-12-22T10:30:00Z",
                                              "status": 409,
                                              "error": "CONCURRENT_UPDATE",
                                              "message": "This incident was modified by another user. Please refresh and try again.",
                                              "path": "/api/incidents/10"
                                            }
                                            """))),
            @ApiResponse(
                    responseCode = "500",
                    description = "Unexpected server error",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping("/{incidentId}/activities")
    @PreAuthorize("hasAnyRole('ADMIN', 'AGENT')")
    public ResponseEntity<ActivityTimelineResponse> getIncidentActivities(
            @Parameter(description = "Positive numeric incident ID", example = "10")
            @PathVariable @Positive(message = "Incident ID must be positive") Long incidentId,
            @Parameter(description = "Zero-based page index", example = "0")
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "Page must be 0 or greater") int page,
            @Parameter(description = "Number of items per page (1-100)", example = "20")
            @RequestParam(defaultValue = "20")
            @Min(value = 1, message = "Size must be at least 1")
            @Max(value = 100, message = "Size cannot exceed 100") int size,
            @Parameter(
                    description = "Sort expression using allowed fields (occurredAt or id) and direction (asc or desc)",
                    example = "occurredAt,desc")
            @RequestParam(required = false, defaultValue = "occurredAt,desc") String sort) {

        return ResponseEntity.ok(timelineService.getTimeline(incidentId, page, size, sort));
    }
}
