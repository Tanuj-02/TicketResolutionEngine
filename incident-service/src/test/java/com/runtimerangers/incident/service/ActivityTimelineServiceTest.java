package com.runtimerangers.incident.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.runtimerangers.incident.dto.response.ActivityTimelineResponse;
import com.runtimerangers.incident.entity.ApplicationService;
import com.runtimerangers.incident.entity.Incident;
import com.runtimerangers.incident.entity.IncidentActivity;
import com.runtimerangers.incident.enums.ActivityType;
import com.runtimerangers.incident.enums.IncidentSeverity;
import com.runtimerangers.incident.exception.ForbiddenOperationException;
import com.runtimerangers.incident.exception.InvalidRequestException;
import com.runtimerangers.incident.exception.ResourceNotFoundException;
import com.runtimerangers.incident.repository.IncidentActivityRepository;
import com.runtimerangers.incident.repository.IncidentRepository;
import com.runtimerangers.incident.security.CurrentUser;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;

class ActivityTimelineServiceTest {

    private IncidentRepository incidentRepository;
    private IncidentActivityRepository activityRepository;
    private CurrentUser currentUser;
    private ActivityTimelineService service;

    @BeforeEach
    void setUp() {
        incidentRepository = mock(IncidentRepository.class);
        activityRepository = mock(IncidentActivityRepository.class);
        currentUser = mock(CurrentUser.class);
        service = new ActivityTimelineService(incidentRepository, activityRepository, currentUser);
    }

    @Test
    void adminGetsPaginatedTimelineSortedByOccurredAtAndIdDescending() {
        Incident incident = createIncident(10L, 202L);
        IncidentActivity a1 = new IncidentActivity(incident, 101L, ActivityType.CREATED, "Incident created");
        ReflectionTestUtils.setField(a1, "id", 1L);
        IncidentActivity a2 = new IncidentActivity(incident, 101L, ActivityType.ASSIGNED, "Assigned to agent 202");
        ReflectionTestUtils.setField(a2, "id", 2L);

        when(currentUser.getRole()).thenReturn("ADMIN");
        when(incidentRepository.findById(10L)).thenReturn(Optional.of(incident));
        Page<IncidentActivity> page = new PageImpl<>(List.of(a2, a1), PageRequest.of(0, 10), 2);
        when(activityRepository.findByIncident_Id(eq(10L), any(Pageable.class))).thenReturn(page);

        ActivityTimelineResponse response = service.getTimeline(10L, 0, 10, "occurredAt,desc");

        assertThat(response.content()).hasSize(2);
        assertThat(response.content().getFirst().id()).isEqualTo(2L);
        assertThat(response.content().getFirst().incidentId()).isEqualTo(10L);
        assertThat(response.content().getFirst().actorUserId()).isEqualTo(101L);
        assertThat(response.content().getFirst().type()).isEqualTo(ActivityType.ASSIGNED);
        assertThat(response.page()).isZero();
        assertThat(response.size()).isEqualTo(10);
        assertThat(response.totalElements()).isEqualTo(2L);
        assertThat(response.totalPages()).isEqualTo(1);

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(activityRepository).findByIncident_Id(eq(10L), pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getSort())
                .isEqualTo(Sort.by(Sort.Order.desc("occurredAt"), Sort.Order.desc("id")));
        verify(activityRepository, never()).save(any());
    }

    @Test
    void assignedAgentCanViewEmptyTimeline() {
        Incident incident = createIncident(10L, 202L);
        when(currentUser.getRole()).thenReturn("AGENT");
        when(currentUser.getUserId()).thenReturn(202L);
        when(incidentRepository.findById(10L)).thenReturn(Optional.of(incident));
        when(activityRepository.findByIncident_Id(eq(10L), any(Pageable.class)))
                .thenReturn(Page.empty(PageRequest.of(0, 20)));

        ActivityTimelineResponse response = service.getTimeline(10L, 0, 20, "occurredAt,asc");

        assertThat(response.content()).isEmpty();
        assertThat(response.totalElements()).isZero();
        assertThat(response.totalPages()).isZero();

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(activityRepository).findByIncident_Id(eq(10L), pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getSort())
                .isEqualTo(Sort.by(Sort.Order.asc("occurredAt"), Sort.Order.asc("id")));
    }

    @Test
    void throwsNotFoundWhenIncidentDoesNotExist() {
        when(currentUser.getRole()).thenReturn("ADMIN");
        when(incidentRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getTimeline(999L, 0, 10, null))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Incident not found");

        verifyNoInteractions(activityRepository);
    }

    @Test
    void throwsForbiddenWhenAgentIsNotAssignedToIncident() {
        Incident incident = createIncident(10L, 202L);
        when(currentUser.getRole()).thenReturn("AGENT");
        when(currentUser.getUserId()).thenReturn(303L);
        when(incidentRepository.findById(10L)).thenReturn(Optional.of(incident));

        assertThatThrownBy(() -> service.getTimeline(10L, 0, 10, null))
                .isInstanceOf(ForbiddenOperationException.class);

        verifyNoInteractions(activityRepository);
    }

    @Test
    void throwsForbiddenWhenRoleIsRegularUser() {
        when(currentUser.getRole()).thenReturn("USER");

        assertThatThrownBy(() -> service.getTimeline(10L, 0, 10, null))
                .isInstanceOf(ForbiddenOperationException.class);

        verifyNoInteractions(incidentRepository);
        verifyNoInteractions(activityRepository);
    }

    @Test
    void rejectsUnsupportedSortAndOutOfRangePagination() {
        Incident incident = createIncident(10L, 202L);
        when(currentUser.getRole()).thenReturn("ADMIN");
        when(incidentRepository.findById(10L)).thenReturn(Optional.of(incident));

        assertThatThrownBy(() -> service.getTimeline(10L, 0, 10, "message,asc"))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("Unsupported sort field");

        assertThatThrownBy(() -> service.getTimeline(10L, 0, 10, "occurredAt,sideways"))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("Invalid sort direction");

        assertThatThrownBy(() -> service.getTimeline(10L, -1, 10, null))
                .isInstanceOf(InvalidRequestException.class);

        assertThatThrownBy(() -> service.getTimeline(10L, 0, 101, null))
                .isInstanceOf(InvalidRequestException.class);
    }

    private Incident createIncident(Long id, Long assignedResponderId) {
        ApplicationService svc = new ApplicationService("Orders API", "prod", "Order management");
        Incident incident = new Incident("INC-" + id, "Timeout", "Request timeout", svc, IncidentSeverity.P2, 101L);
        ReflectionTestUtils.setField(incident, "id", id);
        if (assignedResponderId != null) {
            incident.assign(assignedResponderId);
        }
        return incident;
    }
}
