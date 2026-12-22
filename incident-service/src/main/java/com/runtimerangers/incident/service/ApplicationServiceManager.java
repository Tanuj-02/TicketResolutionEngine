package com.runtimerangers.incident.service;

import com.runtimerangers.incident.dto.request.ApplicationServicePatchRequest;
import com.runtimerangers.incident.dto.request.ApplicationServiceRequest;
import com.runtimerangers.incident.dto.response.ApplicationServiceResponse;
import com.runtimerangers.incident.entity.ApplicationService;
import com.runtimerangers.incident.repository.ApplicationServiceRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class ApplicationServiceManager {

    private final ApplicationServiceRepository repository;

    public ApplicationServiceManager(ApplicationServiceRepository repository) {
        this.repository = repository;
    }

    // Create application service
    @Transactional
    public ApplicationServiceResponse create(ApplicationServiceRequest request) {

        if (repository.existsByNameAndEnvironment(
                request.name(), request.environment())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Application service already exists"
            );
        }

        ApplicationService service = new ApplicationService(
                request.name(),
                request.environment(),
                request.description()
        );

        return mapToResponse(repository.save(service));
    }

    // Get all application services
    @Transactional(readOnly = true)
    public List<ApplicationServiceResponse> getAll() {

        return repository.findAll()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // Update application service

    @Transactional
    public ApplicationServiceResponse update(
            Long id,
            ApplicationServicePatchRequest request) {

        ApplicationService service = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Application service not found"
                ));

        String name = request.name() != null
                ? request.name().trim()
                : service.getName();

        String environment = request.environment() != null
                ? request.environment().trim()
                : service.getEnvironment();

        String description = request.description() != null
                ? request.description().trim()
                : service.getDescription();

        // Validate name and environment
        if (name.isBlank() || environment.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Name and environment cannot be blank"
            );
        }

        // Check duplicate name and environment
        if (repository.existsByNameAndEnvironmentAndIdNot(
                name, environment, id)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Application service already exists"
            );
        }

        // Update catalog details
        service.updateDetails(name, environment, description);

        // Activate or deactivate when requested
        if (request.active() != null) {
            if (request.active()) {
                service.activate();
            } else {
                service.deactivate();
            }
        }

        return mapToResponse(service);
    }


    // Entity to response DTO
    private ApplicationServiceResponse mapToResponse(
            ApplicationService service) {

        return new ApplicationServiceResponse(
                service.getId(),
                service.getName(),
                service.getEnvironment(),
                service.getDescription(),
                service.getActive()
        );
    }
}
