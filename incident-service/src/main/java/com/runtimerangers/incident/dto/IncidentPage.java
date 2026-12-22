package com.runtimerangers.incident.dto;

import java.util.List;

public record IncidentPage(List<IncidentResponse> content, int page, int size, long totalElements) {}
