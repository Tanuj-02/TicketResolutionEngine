package com.runtimerangers.ticketresolutionengine.controller;

import com.runtimerangers.ticketresolutionengine.dto.request.AgentWorkloadRequest;
import com.runtimerangers.ticketresolutionengine.dto.response.AgentWorkloadResponse;
import com.runtimerangers.ticketresolutionengine.service.AdminService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/internal/routing")
public class InternalRoutingController {

    private final AdminService adminService;

    public InternalRoutingController(AdminService adminService) {
        this.adminService = adminService;
    }

    @PostMapping("/agents/workload")
    public List<AgentWorkloadResponse> getAgentWorkload(@Valid @RequestBody AgentWorkloadRequest request) {
        return adminService.getAgentWorkloadByIds(request.agentIds());
    }
}
