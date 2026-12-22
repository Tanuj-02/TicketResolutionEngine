package com.runtimerangers.incident.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.Map;

@Schema(description = "Standardized error response payload returned by the Incident Management Service.")
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(
        @Schema(description = "UTC timestamp when the error occurred", example = "2026-12-22T10:30:00Z")
        Instant timestamp,
        @Schema(description = "HTTP status code", example = "404")
        int status,
        @Schema(description = "Machine-readable error code", example = "NOT_FOUND")
        String error,
        @Schema(description = "Human-readable error message", example = "Incident not found")
        String message,
        @Schema(description = "Request path that produced the error", example = "/api/incidents/10/activities")
        String path,
        @Schema(
                description = "Field-level validation errors (present only on validation failures)",
                example = "{\"agentId\": \"Agent ID is required\"}")
        Map<String, String> fieldErrors
) {
    public static ErrorResponse of(int status, String error, String message, String path) {
        return new ErrorResponse(Instant.now(), status, error, message, path, null);
    }

    public static ErrorResponse validation(
            int status,
            String error,
            String message,
            String path,
            Map<String, String> fieldErrors) {
        return new ErrorResponse(Instant.now(), status, error, message, path, fieldErrors);
    }
}
