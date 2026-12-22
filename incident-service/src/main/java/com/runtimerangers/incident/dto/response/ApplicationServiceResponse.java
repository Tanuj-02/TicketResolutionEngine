package com.runtimerangers.incident.dto.response;

public record ApplicationServiceResponse(
        Long id,
        String name,
        String environment,
        String description,
        boolean active
) {}
