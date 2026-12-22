package com.runtimerangers.incident.service;

import com.runtimerangers.incident.dto.response.ActivityItemResponse;
import com.runtimerangers.incident.dto.response.ActivityTimelineResponse;
import com.runtimerangers.incident.entity.Incident;
import com.runtimerangers.incident.entity.IncidentActivity;
import com.runtimerangers.incident.exception.ForbiddenOperationException;
import com.runtimerangers.incident.exception.InvalidRequestException;
import com.runtimerangers.incident.exception.ResourceNotFoundException;
import com.runtimerangers.incident.repository.IncidentActivityRepository;
import com.runtimerangers.incident.repository.IncidentRepository;
import com.runtimerangers.incident.security.CurrentUser;
import java.util.Objects;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ActivityTimelineService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("occurredAt", "id");

    private final IncidentRepository incidentRepository;
    private final IncidentActivityRepository activityRepository;
    private final CurrentUser currentUser;

    public ActivityTimelineService(
            IncidentRepository incidentRepository,
            IncidentActivityRepository activityRepository,
            CurrentUser currentUser) {
        this.incidentRepository = incidentRepository;
        this.activityRepository = activityRepository;
        this.currentUser = currentUser;
    }

    public ActivityTimelineResponse getTimeline(Long incidentId, int page, int size, String sortParam) {
        if (page < 0) {
            throw new InvalidRequestException("Page index must be 0 or greater.");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new InvalidRequestException("Page size must be between 1 and " + MAX_PAGE_SIZE + ".");
        }

        String role = normalizeRole(currentUser.getRole());
        boolean isAdmin = "ADMIN".equals(role);
        boolean isAgent = "AGENT".equals(role);
        if (!isAdmin && !isAgent) {
            throw new ForbiddenOperationException("Incident timeline access requires an admin or agent role.");
        }

        Incident incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResourceNotFoundException("Incident not found"));

        if (isAgent && !Objects.equals(incident.getAssignedResponderId(), currentUser.getUserId())) {
            throw new ForbiddenOperationException("You do not have permission to view activities for this incident.");
        }

        Sort sort = parseSort(sortParam);
        Pageable pageable = PageRequest.of(page, size, sort);
        Page<IncidentActivity> result = activityRepository.findByIncident_Id(incidentId, pageable);

        return new ActivityTimelineResponse(
                result.getContent().stream().map(ActivityItemResponse::from).toList(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    private String normalizeRole(String role) {
        if (role == null) {
            return "";
        }
        String trimmed = role.trim().toUpperCase();
        return trimmed.startsWith("ROLE_") ? trimmed.substring("ROLE_".length()) : trimmed;
    }

    private Sort parseSort(String sortParam) {
        if (sortParam == null || sortParam.isBlank()) {
            return Sort.by(Sort.Order.desc("occurredAt"), Sort.Order.desc("id"));
        }

        String[] parts = sortParam.split(",", -1);
        if (parts.length > 2) {
            throw new InvalidRequestException("Invalid sort format. Use 'occurredAt,desc' or 'occurredAt,asc'.");
        }

        String field = parts[0].trim();
        if (!ALLOWED_SORT_FIELDS.contains(field)) {
            throw new InvalidRequestException(
                    "Unsupported sort field '" + field + "'. Allowed fields: occurredAt, id.");
        }

        Sort.Direction direction = Sort.Direction.DESC;
        if (parts.length == 2 && !parts[1].isBlank()) {
            String dirToken = parts[1].trim();
            if ("asc".equalsIgnoreCase(dirToken)) {
                direction = Sort.Direction.ASC;
            } else if ("desc".equalsIgnoreCase(dirToken)) {
                direction = Sort.Direction.DESC;
            } else {
                throw new InvalidRequestException(
                        "Invalid sort direction '" + dirToken + "'. Use 'asc' or 'desc'.");
            }
        }

        if ("id".equals(field)) {
            return Sort.by(new Sort.Order(direction, "id"));
        }
        // Always include id as a deterministic tie-breaker when timestamps match.
        return Sort.by(new Sort.Order(direction, "occurredAt"), new Sort.Order(direction, "id"));
    }
}
