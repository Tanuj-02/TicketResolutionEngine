package com.runtimerangers.sla.controller;

import com.runtimerangers.sla.dto.response.SlaEscalationPageResponse;
import com.runtimerangers.sla.service.SlaEscalationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/sla/escalations")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class SlaEscalationController {

    private final SlaEscalationService slaEscalationService;

    @GetMapping
    public ResponseEntity<SlaEscalationPageResponse> getEscalations(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String status
    ) {
        return ResponseEntity.ok(slaEscalationService.getEscalations(page, size, priority, status));
    }
}
