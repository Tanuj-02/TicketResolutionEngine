package com.runtimerangers.ticketresolutionengine.dto.request;

import com.runtimerangers.ticketresolutionengine.enums.Role;
import jakarta.validation.constraints.NotNull;

public record UpdateUserRoleRequest(@NotNull Role role) {}
