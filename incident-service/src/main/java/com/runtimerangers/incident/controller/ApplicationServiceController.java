
package com.runtimerangers.incident.controller;

import com.runtimerangers.incident.dto.request.ApplicationServicePatchRequest;
import com.runtimerangers.incident.dto.request.ApplicationServiceRequest;
import com.runtimerangers.incident.dto.response.ApplicationServiceResponse;
import com.runtimerangers.incident.service.ApplicationServiceManager;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/application-services")
public class ApplicationServiceController {

    private final ApplicationServiceManager manager;

    public ApplicationServiceController(
            ApplicationServiceManager manager) {
        this.manager = manager;
    }

    // Create application service
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApplicationServiceResponse create(
            @Valid @RequestBody ApplicationServiceRequest request) {

        return manager.create(request);
    }

    // Get all application services
    @GetMapping
    public List<ApplicationServiceResponse> getAll() {

        return manager.getAll();
    }

    // Update application service
    @PatchMapping("/{id}")
    public ApplicationServiceResponse update(
            @PathVariable Long id,
            @Valid @RequestBody ApplicationServicePatchRequest request) {

        return manager.update(id, request);
    }
}
