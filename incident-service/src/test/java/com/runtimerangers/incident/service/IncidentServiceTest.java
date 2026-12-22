package com.runtimerangers.incident.service;

import com.runtimerangers.incident.dto.response.IncidentResponse;
import com.runtimerangers.incident.dto.response.PageResponse;
import com.runtimerangers.incident.entity.ApplicationService;
import com.runtimerangers.incident.entity.Incident;
import com.runtimerangers.incident.enums.ActivityType;
import com.runtimerangers.incident.enums.IncidentSeverity;
import com.runtimerangers.incident.enums.IncidentStatus;
import com.runtimerangers.incident.repository.IncidentRepository;
import com.runtimerangers.incident.security.CurrentUser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IncidentServiceTest {

    private static final Long AGENT_ID = 42L;

    @Mock
    private IncidentRepository incidentRepository;

    @Mock
    private AgentVerificationClient agentVerificationClient;

    @Mock
    private ActivityRecorder activityRecorder;

    @Mock
    private CurrentUser currentUser;

    @InjectMocks
    private IncidentService incidentService;

    private Incident buildIncident(Long id, Long assignedResponderId, IncidentStatus status) {
        ApplicationService service = new ApplicationService("payments", "prod", "Payments API");
        ReflectionTestUtils.setField(service, "id", 7L);

        Incident incident = new Incident("INC-101", "Timeout", "API timeout", service, IncidentSeverity.P1, 1L);
        ReflectionTestUtils.setField(incident, "id", id);
        ReflectionTestUtils.setField(incident, "version", 0L);

        if (assignedResponderId != null) {
            incident.assign(assignedResponderId);
        }
        if (status == IncidentStatus.ACKNOWLEDGED
                || status == IncidentStatus.INVESTIGATING
                || status == IncidentStatus.RESOLVED
                || status == IncidentStatus.CLOSED) {
            incident.acknowledge();
        }
        if (status == IncidentStatus.INVESTIGATING
                || status == IncidentStatus.RESOLVED
                || status == IncidentStatus.CLOSED) {
            incident.investigate();
        }
        if (status == IncidentStatus.RESOLVED
                || status == IncidentStatus.CLOSED) {
            incident.resolve("Initial fix");
        }
        if (status == IncidentStatus.CLOSED) {
            incident.close();
        }
        return incident;
    }

    @Test
    void getAssignedIncidents_returnsPaginatedIncidentsScopedToAuthenticatedResponder() {
        Pageable pageable = PageRequest.of(0, 20);
        Incident incident = buildIncident(10L, AGENT_ID, IncidentStatus.OPEN);
        Page<Incident> page = new PageImpl<>(List.of(incident), pageable, 1);

        when(currentUser.getUserId()).thenReturn(AGENT_ID);
        when(incidentRepository.findByAssignedResponderId(AGENT_ID, pageable)).thenReturn(page);

        PageResponse<IncidentResponse> result = incidentService.getAssignedIncidents(pageable);

        assertThat(result.page()).isEqualTo(0);
        assertThat(result.size()).isEqualTo(20);
        assertThat(result.totalElements()).isEqualTo(1);
        assertThat(result.content()).hasSize(1);
        assertThat(result.content().getFirst().id()).isEqualTo(10L);
        assertThat(result.content().getFirst().applicationServiceId()).isEqualTo(7L);
        assertThat(result.content().getFirst().assignedResponderId()).isEqualTo(AGENT_ID);
        assertThat(result.content().getFirst().status()).isEqualTo(IncidentStatus.OPEN);
        verify(incidentRepository).findByAssignedResponderId(AGENT_ID, pageable);
    }

    @Test
    void getAssignedIncidents_isReadOnlyTransactional() throws NoSuchMethodException {
        Method method = IncidentService.class.getMethod("getAssignedIncidents", Pageable.class);
        Transactional transactional = method.getAnnotation(Transactional.class);

        assertThat(transactional).isNotNull();
        assertThat(transactional.readOnly()).isTrue();
    }

    @Test
    void acknowledgeIncident_transitionsOpenIncidentAndRecordsActivity() throws NoSuchMethodException {
        Incident incident = buildIncident(10L, AGENT_ID, IncidentStatus.OPEN);
        when(currentUser.getUserId()).thenReturn(AGENT_ID);
        when(incidentRepository.findById(10L)).thenReturn(Optional.of(incident));

        IncidentResponse response = incidentService.acknowledgeIncident(10L);

        assertThat(response.status()).isEqualTo(IncidentStatus.ACKNOWLEDGED);
        assertThat(response.acknowledgedAt()).isNotNull();
        verify(activityRecorder).record(incident, AGENT_ID, ActivityType.ACKNOWLEDGED, "Incident acknowledged");
        verify(incidentRepository).save(incident);

        Method method = IncidentService.class.getMethod("acknowledgeIncident", Long.class);
        assertThat(method.getAnnotation(Transactional.class)).isNotNull();
    }

    @Test
    void acknowledgeIncident_rejectsMissingIncidentWith404() {
        when(currentUser.getUserId()).thenReturn(AGENT_ID);
        when(incidentRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> incidentService.acknowledgeIncident(99L))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);

        verifyNoInteractions(activityRecorder);
    }

    @Test
    void acknowledgeIncident_rejectsOtherResponderWith404() {
        Incident incident = buildIncident(10L, 999L, IncidentStatus.OPEN);
        when(currentUser.getUserId()).thenReturn(AGENT_ID);
        when(incidentRepository.findById(10L)).thenReturn(Optional.of(incident));

        assertThatThrownBy(() -> incidentService.acknowledgeIncident(10L))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);

        assertThat(incident.getStatus()).isEqualTo(IncidentStatus.OPEN);
        verifyNoInteractions(activityRecorder);
        verifyNoMoreInteractions(incidentRepository);
    }

    @Test
    void acknowledgeIncident_rejectsInvalidTransitionWith409() {
        Incident incident = buildIncident(10L, AGENT_ID, IncidentStatus.ACKNOWLEDGED);
        when(currentUser.getUserId()).thenReturn(AGENT_ID);
        when(incidentRepository.findById(10L)).thenReturn(Optional.of(incident));

        assertThatThrownBy(() -> incidentService.acknowledgeIncident(10L))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);

        verifyNoInteractions(activityRecorder);
        verifyNoMoreInteractions(incidentRepository);
    }

    @Test
    void investigateIncident_transitionsAcknowledgedIncidentAndRecordsActivity() throws NoSuchMethodException {
        Incident incident = buildIncident(10L, AGENT_ID, IncidentStatus.ACKNOWLEDGED);
        when(currentUser.getUserId()).thenReturn(AGENT_ID);
        when(incidentRepository.findById(10L)).thenReturn(Optional.of(incident));

        IncidentResponse response = incidentService.investigateIncident(10L);

        assertThat(response.status()).isEqualTo(IncidentStatus.INVESTIGATING);
        verify(activityRecorder).record(incident, AGENT_ID, ActivityType.INVESTIGATION_STARTED, "Investigation started");
        verify(incidentRepository).save(incident);

        Method method = IncidentService.class.getMethod("investigateIncident", Long.class);
        assertThat(method.getAnnotation(Transactional.class)).isNotNull();
    }

    @Test
    void investigateIncident_rejectsOtherResponderWith404() {
        Incident incident = buildIncident(10L, 999L, IncidentStatus.ACKNOWLEDGED);
        when(currentUser.getUserId()).thenReturn(AGENT_ID);
        when(incidentRepository.findById(10L)).thenReturn(Optional.of(incident));

        assertThatThrownBy(() -> incidentService.investigateIncident(10L))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);

        assertThat(incident.getStatus()).isEqualTo(IncidentStatus.ACKNOWLEDGED);
        verifyNoInteractions(activityRecorder);
        verifyNoMoreInteractions(incidentRepository);
    }

    @Test
    void investigateIncident_rejectsInvalidTransitionWith409() {
        Incident incident = buildIncident(10L, AGENT_ID, IncidentStatus.OPEN);
        when(currentUser.getUserId()).thenReturn(AGENT_ID);
        when(incidentRepository.findById(10L)).thenReturn(Optional.of(incident));

        assertThatThrownBy(() -> incidentService.investigateIncident(10L))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);

        verifyNoInteractions(activityRecorder);
        verifyNoMoreInteractions(incidentRepository);
    }

    @Test
    void addInvestigationNote_recordsTrimmedNoteDuringInvestigation() throws NoSuchMethodException {
        Incident incident = buildIncident(10L, AGENT_ID, IncidentStatus.INVESTIGATING);
        when(currentUser.getUserId()).thenReturn(AGENT_ID);
        when(incidentRepository.findById(10L)).thenReturn(Optional.of(incident));

        IncidentResponse response = incidentService.addInvestigationNote(10L, "  Checked DB pool metrics  ");

        assertThat(response.status()).isEqualTo(IncidentStatus.INVESTIGATING);
        verify(activityRecorder).record(incident, AGENT_ID, ActivityType.NOTE_ADDED, "Checked DB pool metrics");

        Method method = IncidentService.class.getMethod("addInvestigationNote", Long.class, String.class);
        assertThat(method.getAnnotation(Transactional.class)).isNotNull();
    }

    @Test
    void addInvestigationNote_rejectsNoteOutsideInvestigatingWith409() {
        Incident incident = buildIncident(10L, AGENT_ID, IncidentStatus.ACKNOWLEDGED);
        when(currentUser.getUserId()).thenReturn(AGENT_ID);
        when(incidentRepository.findById(10L)).thenReturn(Optional.of(incident));

        assertThatThrownBy(() -> incidentService.addInvestigationNote(10L, "Investigating"))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);

        verifyNoInteractions(activityRecorder);
    }

    @Test
    void addInvestigationNote_rejectsBlankAndOversizedNoteWith400() {
        Incident incident = buildIncident(10L, AGENT_ID, IncidentStatus.INVESTIGATING);
        when(currentUser.getUserId()).thenReturn(AGENT_ID);
        when(incidentRepository.findById(10L)).thenReturn(Optional.of(incident));

        assertThatThrownBy(() -> incidentService.addInvestigationNote(10L, "   "))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);

        String tooLong = "a".repeat(1001);
        assertThatThrownBy(() -> incidentService.addInvestigationNote(10L, tooLong))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);

        verifyNoInteractions(activityRecorder);
    }

    @Test
    void addInvestigationNote_rejectsOtherResponderWith404() {
        Incident incident = buildIncident(10L, 999L, IncidentStatus.INVESTIGATING);
        when(currentUser.getUserId()).thenReturn(AGENT_ID);
        when(incidentRepository.findById(10L)).thenReturn(Optional.of(incident));

        assertThatThrownBy(() -> incidentService.addInvestigationNote(10L, "Note"))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);

        verifyNoInteractions(activityRecorder);
    }

    @Test
    void resolveIncident_transitionsInvestigatingIncidentAndRecordsActivity() throws NoSuchMethodException {
        Incident incident = buildIncident(10L, AGENT_ID, IncidentStatus.INVESTIGATING);
        when(currentUser.getUserId()).thenReturn(AGENT_ID);
        when(incidentRepository.findById(10L)).thenReturn(Optional.of(incident));

        IncidentResponse response = incidentService.resolveIncident(10L, "  Fixed connection pool  ");

        assertThat(response.status()).isEqualTo(IncidentStatus.RESOLVED);
        assertThat(response.resolution()).isEqualTo("Fixed connection pool");
        assertThat(response.resolvedAt()).isNotNull();
        verify(activityRecorder).record(
                incident,
                AGENT_ID,
                ActivityType.RESOLVED,
                "Incident resolved: Fixed connection pool"
        );
        verify(incidentRepository).save(incident);

        Method method = IncidentService.class.getMethod("resolveIncident", Long.class, String.class);
        assertThat(method.getAnnotation(Transactional.class)).isNotNull();
    }

    @Test
    void resolveIncident_capsActivityMessageWhilePreservingFullResolution() {
        Incident incident = buildIncident(10L, AGENT_ID, IncidentStatus.INVESTIGATING);
        String longResolution = "r".repeat(1500);
        String expectedMessage = ("Incident resolved: " + longResolution).substring(0, 997) + "...";

        when(currentUser.getUserId()).thenReturn(AGENT_ID);
        when(incidentRepository.findById(10L)).thenReturn(Optional.of(incident));

        IncidentResponse response = incidentService.resolveIncident(10L, longResolution);

        assertThat(response.resolution()).isEqualTo(longResolution);
        verify(activityRecorder).record(incident, AGENT_ID, ActivityType.RESOLVED, expectedMessage);
        verify(incidentRepository).save(incident);
    }

    @Test
    void resolveIncident_rejectsBlankResolutionAndInvalidTransitionAndOtherResponder() {
        Incident investigating = buildIncident(10L, AGENT_ID, IncidentStatus.INVESTIGATING);
        when(currentUser.getUserId()).thenReturn(AGENT_ID);
        when(incidentRepository.findById(10L)).thenReturn(Optional.of(investigating));

        assertThatThrownBy(() -> incidentService.resolveIncident(10L, "   "))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);

        Incident acknowledged = buildIncident(11L, AGENT_ID, IncidentStatus.ACKNOWLEDGED);
        when(incidentRepository.findById(11L)).thenReturn(Optional.of(acknowledged));

        assertThatThrownBy(() -> incidentService.resolveIncident(11L, "Done"))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);

        Incident otherAgent = buildIncident(12L, 999L, IncidentStatus.INVESTIGATING);
        when(incidentRepository.findById(12L)).thenReturn(Optional.of(otherAgent));

        assertThatThrownBy(() -> incidentService.resolveIncident(12L, "Done"))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);

        verifyNoInteractions(activityRecorder);
    }
}
