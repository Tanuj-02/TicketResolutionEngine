package com.runtimerangers.routing.controller;

import com.runtimerangers.routing.dto.AgentCapacityWorkloadResponse;
import com.runtimerangers.routing.service.AgentWorkloadService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/routing/admin/agents")
@RequiredArgsConstructor
public class AdminWorkloadController {

    private final AgentWorkloadService agentWorkloadService;

    @GetMapping("/workload")
    public ResponseEntity<List<AgentCapacityWorkloadResponse>> getAgentWorkload(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization
    ) {
        return ResponseEntity.ok(
                agentWorkloadService.getAgentWorkloads(authorization)
        );
    }
}