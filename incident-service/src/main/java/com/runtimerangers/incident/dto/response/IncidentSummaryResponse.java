package com.runtimerangers.incident.dto.response;


import com.runtimerangers.incident.enums.IncidentSeverity;
import com.runtimerangers.incident.enums.IncidentStatus;

import java.time.Instant;

public record IncidentSummaryResponse(

        Long id,

        String code,

        String title,

        String service,

        IncidentSeverity severity,

        IncidentStatus status,

        Long assignee,

        Instant createdAt

) {}
