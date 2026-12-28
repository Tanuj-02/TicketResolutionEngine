package com.runtimerangers.sla.controller;

import com.runtimerangers.sla.dto.SlaPolicyResponse;
import com.runtimerangers.sla.dto.UpdateSlaPolicyRequest;
import com.runtimerangers.sla.service.SlaPolicyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/sla-policies")
@RequiredArgsConstructor
public class SlaPolicyController {

    private final SlaPolicyService slaPolicyService;

    @GetMapping
    public List<SlaPolicyResponse> getAllPolicies() {
        return slaPolicyService.getAllPolicies();
    }

    @PutMapping("/{priority}")
    public SlaPolicyResponse updatePolicy(
            @PathVariable String priority,
            @Valid @RequestBody UpdateSlaPolicyRequest request
    ) {
        return slaPolicyService.updatePolicy(priority, request);
    }
}