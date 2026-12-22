package com.runtimerangers.incident.dto.response;

import java.util.List;

public record ActivityTimelineResponse(
        List<ActivityItemResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {}
