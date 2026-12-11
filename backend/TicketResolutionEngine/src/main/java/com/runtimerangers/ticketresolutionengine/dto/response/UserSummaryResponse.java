package com.runtimerangers.ticketresolutionengine.dto.response;

import com.runtimerangers.ticketresolutionengine.enums.Role;

public record UserSummaryResponse(Long id, String username, String email, Role role, boolean enabled) {}
