package com.runtimerangers.ticketresolutionengine.service;

import com.runtimerangers.ticketresolutionengine.entity.User;
import com.runtimerangers.ticketresolutionengine.enums.AssignmentFailureReason;

public record AgentSelectionResult(User selectedAgent,
                                   AssignmentFailureReason failureReason) {
    public boolean isSuccessful(){
        return selectedAgent != null;
    }
}