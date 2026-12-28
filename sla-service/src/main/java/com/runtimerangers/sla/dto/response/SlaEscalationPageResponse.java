package com.runtimerangers.sla.dto.response;

import java.util.List;

public record SlaEscalationPageResponse(
        List<SlaEscalationItemResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        SlaEscalationSummaryResponse summary
) {
}
