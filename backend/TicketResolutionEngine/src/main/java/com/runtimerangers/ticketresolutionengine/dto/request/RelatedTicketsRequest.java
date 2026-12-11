package com.runtimerangers.ticketresolutionengine.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record RelatedTicketsRequest(
        @io.swagger.v3.oas.annotations.media.Schema(description = "ID of the related ticket category", example = "3")
        @NotNull @Positive Long categoryId
) {
}
