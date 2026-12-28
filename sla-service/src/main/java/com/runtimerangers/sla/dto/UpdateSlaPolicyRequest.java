package com.runtimerangers.sla.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
public record UpdateSlaPolicyRequest(@NotNull(message = "Target minutes is required")
                                     @Min(value = 1, message = "Target minutes must be greater than zero")
                                     Integer targetMinutes,

                                     @NotNull(message = "Warning lead minutes is required")
                                     @Min(value = 0, message = "Warning lead minutes cannot be negative")
                                     Integer warningLeadMinutes

) {
}
