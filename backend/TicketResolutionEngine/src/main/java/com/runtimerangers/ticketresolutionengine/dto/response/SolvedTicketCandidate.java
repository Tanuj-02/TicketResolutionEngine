package com.runtimerangers.ticketresolutionengine.dto.response;

public record SolvedTicketCandidate(Long id, Long categoryId, String title,
                                    String description, String resolution) {
}
