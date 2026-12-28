package com.runtimerangers.sla.dto;

public record SlaPolicyResponse(
        String priority,
        Integer targetMinutes,
        Integer warningLeadMinutes
) {
}