package com.runtimerangers.incident.exception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.runtimerangers.incident.controller.IncidentController;
import com.runtimerangers.incident.dto.request.AssignIncidentRequest;
import com.runtimerangers.incident.entity.ApplicationService;
import com.runtimerangers.incident.entity.Incident;
import com.runtimerangers.incident.enums.IncidentSeverity;
import com.runtimerangers.incident.service.IncidentService;
import jakarta.persistence.OptimisticLockException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

class ValidationAndConcurrencyTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void assignIncidentRequestRejectsNullAndNonPositiveAgentId() {
        AssignIncidentRequest nullReq = new AssignIncidentRequest();
        Set<ConstraintViolation<AssignIncidentRequest>> nullViolations = validator.validate(nullReq);
        assertThat(nullViolations).extracting(v -> v.getPropertyPath().toString()).containsExactly("agentId");
        assertThat(nullViolations).extracting(ConstraintViolation::getMessage).containsExactly("Agent ID is required");

        AssignIncidentRequest zeroReq = new AssignIncidentRequest();
        zeroReq.setAgentId(0L);
        Set<ConstraintViolation<AssignIncidentRequest>> zeroViolations = validator.validate(zeroReq);
        assertThat(zeroViolations).extracting(ConstraintViolation::getMessage)
                .containsExactly("Agent ID must be positive");

        AssignIncidentRequest validReq = new AssignIncidentRequest();
        validReq.setAgentId(42L);
        assertThat(validator.validate(validReq)).isEmpty();
    }

    @Test
    void incidentControllerRejectsInvalidBodyAndNonPositivePathId() throws Exception {
        IncidentService incidentService = mock(IncidentService.class);
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new IncidentController(incidentService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        mockMvc.perform(put("/api/incidents/10/assign")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors.agentId").value("Agent ID is required"));

        mockMvc.perform(put("/api/incidents/10/assign")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"agentId\": -3}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors.agentId").value("Agent ID must be positive"));

        mockMvc.perform(put("/api/incidents/0/assign")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"agentId\": 5}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors.incidentId").value("Incident ID must be positive"));

        mockMvc.perform(put("/api/incidents/abc/assign")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"agentId\": 5}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("Invalid value for parameter 'incidentId'"));

        verifyNoInteractions(incidentService);
    }

    @Test
    void globalHandlerMapsOptimisticLockingAndConstraintConflictsTo409() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new ConflictTestController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        mockMvc.perform(get("/conflict/spring-optimistic"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("CONCURRENT_UPDATE"))
                .andExpect(jsonPath("$.message")
                        .value("This incident was modified by another user. Please refresh and try again."));

        mockMvc.perform(get("/conflict/jpa-optimistic"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("CONCURRENT_UPDATE"))
                .andExpect(jsonPath("$.message")
                        .value("This incident was modified by another user. Please refresh and try again."));

        mockMvc.perform(get("/conflict/data-integrity"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("CONFLICT"))
                .andExpect(jsonPath("$.message").value("The request conflicts with existing data."))
                .andExpect(content().string(not(containsString("UNIQUE KEY"))))
                .andExpect(content().string(not(containsString("application_services"))));

        mockMvc.perform(get("/conflict/constraint-violation"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors.severity").value("must be P1, P2, P3, or P4"));

        mockMvc.perform(get("/conflict/severity").param("severity", "P9"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("Invalid value for parameter 'severity'"));
    }

    @Test
    void incidentDomainValidationRejectsBlankResolution() {
        ApplicationService service = new ApplicationService("Billing API", "prod", "Handles payments");
        Incident incident = new Incident("INC-1001", "Outage", "500 errors", service, IncidentSeverity.P1, 101L);
        incident.assign(202L);
        incident.acknowledge();
        incident.investigate();

        assertThatThrownBy(() -> incident.resolve("   "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("A resolution is required.");
    }

    @RestController
    @RequestMapping("/conflict")
    static class ConflictTestController {
        @GetMapping("/spring-optimistic")
        String springOptimistic() {
            throw new ObjectOptimisticLockingFailureException(Incident.class, 1L);
        }

        @GetMapping("/jpa-optimistic")
        String jpaOptimistic() {
            throw new OptimisticLockException("stale row");
        }

        @GetMapping("/data-integrity")
        String dataIntegrity() {
            throw new DataIntegrityViolationException("Duplicate entry for UNIQUE KEY on application_services");
        }

        @GetMapping("/constraint-violation")
        String constraintViolation() {
            ConstraintViolation<?> violation = mock(ConstraintViolation.class);
            jakarta.validation.Path path = mock(jakarta.validation.Path.class);
            org.mockito.Mockito.when(path.toString()).thenReturn("create.severity");
            org.mockito.Mockito.when(violation.getPropertyPath()).thenReturn(path);
            org.mockito.Mockito.when(violation.getMessage()).thenReturn("must be P1, P2, P3, or P4");
            throw new ConstraintViolationException("Validation failed", Set.of(violation));
        }

        @GetMapping("/severity")
        String severity(@RequestParam IncidentSeverity severity) {
            return severity.name();
        }
    }
}
