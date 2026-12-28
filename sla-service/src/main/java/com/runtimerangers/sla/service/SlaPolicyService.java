package com.runtimerangers.sla.service;

import com.runtimerangers.sla.dto.SlaPolicyResponse;
import com.runtimerangers.sla.dto.UpdateSlaPolicyRequest;
import com.runtimerangers.sla.entity.SlaPolicy;
import com.runtimerangers.sla.repository.SlaPolicyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.Locale;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SlaPolicyService {

    private final SlaPolicyRepository policies;

    @Transactional(readOnly = true)
    public List<SlaPolicyResponse> getAllPolicies() {
        return policies.findAll()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public SlaPolicyResponse updatePolicy(
            String priority,
            UpdateSlaPolicyRequest request
    ) {
        String normalizedPriority = priority.toUpperCase(Locale.ROOT);

        if (request.warningLeadMinutes() >= request.targetMinutes()) {
            throw new IllegalArgumentException(
                    "Warning lead minutes must be less than target minutes"
            );
        }

        SlaPolicy policy = policies.findById(normalizedPriority)
                .orElseThrow(() -> new IllegalArgumentException(
                        "No SLA policy found for priority: " + normalizedPriority
                ));

        policy.setTargetMinutes(request.targetMinutes());
        policy.setWarningLeadMinutes(request.warningLeadMinutes());

        return toResponse(policies.save(policy));
    }

    private SlaPolicyResponse toResponse(SlaPolicy policy) {
        return new SlaPolicyResponse(
                policy.getPriority(),
                policy.getTargetMinutes(),
                policy.getWarningLeadMinutes()
        );
    }
}
