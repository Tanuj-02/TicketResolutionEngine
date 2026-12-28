package com.runtimerangers.ticketresolutionengine.service;

import com.runtimerangers.ticketresolutionengine.entity.ProcessedRoutingEvent;
import com.runtimerangers.ticketresolutionengine.entity.Ticket;
import com.runtimerangers.ticketresolutionengine.entity.User;
import com.runtimerangers.ticketresolutionengine.enums.AssignmentFailureReason;
import com.runtimerangers.ticketresolutionengine.enums.Role;
import com.runtimerangers.ticketresolutionengine.enums.TicketStatus;
import com.runtimerangers.ticketresolutionengine.event.RoutingDecided;
import com.runtimerangers.ticketresolutionengine.event.RoutingOutcome;
import com.runtimerangers.ticketresolutionengine.repository.ProcessedRoutingEventRepository;
import com.runtimerangers.ticketresolutionengine.repository.TicketRepository;
import com.runtimerangers.ticketresolutionengine.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RoutingDecisionServiceTest {

    private static final Long TICKET_ID = 42L;
    private static final Long AGENT_ID = 17L;

    @Mock
    private TicketRepository ticketRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ProcessedRoutingEventRepository processedEventRepository;

    @InjectMocks
    private RoutingDecisionService service;

    @Mock
    private Ticket ticket;

    @Mock
    private User agent;

    @BeforeEach
    void setUp() {
        lenient().when(processedEventRepository.findById(any(UUID.class)))
                .thenReturn(Optional.empty());

        lenient().when(ticketRepository.findByIdForUpdate(TICKET_ID))
                .thenReturn(Optional.of(ticket));

        lenient().when(ticket.getAssignedAgent()).thenReturn(null);
        lenient().when(ticket.getStatus()).thenReturn(TicketStatus.OPEN);
    }

    private RoutingDecided selectedEvent() {
        return new RoutingDecided(
                UUID.randomUUID(),
                TICKET_ID,
                RoutingOutcome.SELECTED,
                AGENT_ID,
                Instant.parse("2026-12-26T04:30:01Z")
        );
    }

    private RoutingDecided unassignedEvent(RoutingOutcome outcome) {
        return new RoutingDecided(
                UUID.randomUUID(),
                TICKET_ID,
                outcome,
                null,
                Instant.parse("2026-12-26T04:30:01Z")
        );
    }

    private void givenAvailableAgent(long activeWorkload, int capacity) {
        when(userRepository.findByIdAndRoleForUpdate(AGENT_ID, Role.AGENT))
                .thenReturn(Optional.of(agent));
        when(agent.getId()).thenReturn(AGENT_ID);
        when(agent.isEnabled()).thenReturn(true);
        when(agent.getMaxCapacity()).thenReturn(capacity);
        when(ticketRepository.countByAssignedAgent_IdAndStatusIn(
                eq(AGENT_ID),
                eq(List.of(TicketStatus.ASSIGNED, TicketStatus.IN_PROGRESS))
        )).thenReturn(activeWorkload);
    }

    private void assertProcessedResult(String expectedResult) {
        ArgumentCaptor<ProcessedRoutingEvent> captor =
                ArgumentCaptor.forClass(ProcessedRoutingEvent.class);

        verify(processedEventRepository).saveAndFlush(captor.capture());

        assertEquals(expectedResult, captor.getValue().getProcessingResult());
        assertEquals(TICKET_ID, captor.getValue().getTicketId());
    }

    @Test
    void selectedAgentIsAssignedWhenTicketIsOpenAndAgentHasCapacity() {
        givenAvailableAgent(2, 5);

        service.applyDecision(selectedEvent());

        verify(ticket).setAssignedAgent(agent);
        verify(ticket).setStatus(TicketStatus.ASSIGNED);
        verify(ticket).setAssignmentFailureReason(null);
        verify(ticketRepository).save(ticket);
        assertProcessedResult("AUTO_ASSIGNED_17");
    }

    @Test
    void existingManualAssignmentIsPreserved() {
        User manuallyAssignedAgent = org.mockito.Mockito.mock(User.class);
        when(ticket.getAssignedAgent()).thenReturn(manuallyAssignedAgent);

        service.applyDecision(selectedEvent());

        verify(ticketRepository, never()).save(ticket);
        verify(ticket, never()).setAssignedAgent(any(User.class));
        verify(userRepository, never())
                .findByIdAndRoleForUpdate(any(), any());

        assertProcessedResult("MANUAL_ASSIGNMENT_PRESERVED");
    }

    @Test
    void ticketThatIsNotOpenIsNotAutomaticallyAssigned() {
        when(ticket.getStatus()).thenReturn(TicketStatus.IN_PROGRESS);

        service.applyDecision(selectedEvent());

        verify(userRepository, never())
                .findByIdAndRoleForUpdate(any(), any());
        verify(ticketRepository, never()).save(ticket);

        assertProcessedResult("TICKET_NOT_OPEN");
    }

    @Test
    void duplicateEventIsIgnored() {
        RoutingDecided event = selectedEvent();

        ProcessedRoutingEvent existing = new ProcessedRoutingEvent(
                event.eventId(),
                TICKET_ID,
                event.outcome().name(),
                "AUTO_ASSIGNED_17"
        );

        when(processedEventRepository.findById(event.eventId()))
                .thenReturn(Optional.of(existing));

        service.applyDecision(event);

        verifyNoInteractions(ticketRepository, userRepository);
        verify(processedEventRepository, never()).saveAndFlush(any());
    }

    @Test
    void eventIdReusedForDifferentTicketIsRejected() {
        RoutingDecided event = selectedEvent();

        ProcessedRoutingEvent existing = new ProcessedRoutingEvent(
                event.eventId(),
                999L,
                event.outcome().name(),
                "AUTO_ASSIGNED_17"
        );

        when(processedEventRepository.findById(event.eventId()))
                .thenReturn(Optional.of(existing));

        assertThrows(
                IllegalStateException.class,
                () -> service.applyDecision(event)
        );

        verifyNoInteractions(ticketRepository, userRepository);
    }

    @Test
    void missingTicketIsRecordedAndIgnored() {
        when(ticketRepository.findByIdForUpdate(TICKET_ID))
                .thenReturn(Optional.empty());

        service.applyDecision(selectedEvent());

        assertProcessedResult("TICKET_NOT_FOUND");
        verifyNoInteractions(userRepository);
    }

    @Test
    void disabledAgentKeepsTicketOpenAndRecordsReason() {
        when(userRepository.findByIdAndRoleForUpdate(AGENT_ID, Role.AGENT))
                .thenReturn(Optional.of(agent));
        when(agent.isEnabled()).thenReturn(false);

        service.applyDecision(selectedEvent());

        verify(ticket).setStatus(TicketStatus.OPEN);
        verify(ticket).setAssignedAgent(null);
        verify(ticket).setAssignmentFailureReason(
                AssignmentFailureReason.AGENT_DISABLED
        );
        verify(ticketRepository).save(ticket);

        assertProcessedResult("UNASSIGNED_AGENT_DISABLED");
    }

    @Test
    void missingAgentKeepsTicketOpenAndRecordsReason() {
        when(userRepository.findByIdAndRoleForUpdate(AGENT_ID, Role.AGENT))
                .thenReturn(Optional.empty());

        service.applyDecision(selectedEvent());

        verify(ticket).setAssignmentFailureReason(
                AssignmentFailureReason.AGENT_NOT_FOUND
        );
        verify(ticket).setStatus(TicketStatus.OPEN);
        verify(ticketRepository).save(ticket);

        assertProcessedResult("UNASSIGNED_AGENT_NOT_FOUND");
    }

    @Test
    void agentAtCapacityKeepsTicketOpenAndRecordsReason() {
        givenAvailableAgent(5, 5);

        service.applyDecision(selectedEvent());

        verify(ticket).setAssignmentFailureReason(
                AssignmentFailureReason.AGENT_AT_CAPACITY
        );
        verify(ticket).setStatus(TicketStatus.OPEN);
        verify(ticket).setAssignedAgent(null);
        verify(ticketRepository).save(ticket);

        assertProcessedResult("UNASSIGNED_AGENT_AT_CAPACITY");
    }

    @Test
    void selectedOutcomeWithZeroCapacityIsRejectedAsUnavailable() {
        givenAvailableAgent(0, 0);

        service.applyDecision(selectedEvent());

        verify(ticket).setAssignmentFailureReason(
                AssignmentFailureReason.AGENT_AT_CAPACITY
        );
        verify(ticket).setStatus(TicketStatus.OPEN);
        verify(ticketRepository).save(ticket);

        assertProcessedResult("UNASSIGNED_AGENT_AT_CAPACITY");
    }

    @Test
    void noSkillMatchKeepsTicketOpenAndRecordsReason() {
        service.applyDecision(
                unassignedEvent(RoutingOutcome.NO_SKILL_MATCH)
        );

        verify(ticket).setStatus(TicketStatus.OPEN);
        verify(ticket).setAssignedAgent(null);
        verify(ticket).setAssignmentFailureReason(
                AssignmentFailureReason.NO_SKILL_MATCH
        );
        verify(ticketRepository).save(ticket);

        assertProcessedResult("UNASSIGNED_NO_SKILL_MATCH");
        verifyNoInteractions(userRepository);
    }

    @Test
    void categoryUnmappedKeepsTicketOpenAndRecordsReason() {
        service.applyDecision(
                unassignedEvent(RoutingOutcome.CATEGORY_UNMAPPED)
        );

        verify(ticket).setAssignmentFailureReason(
                AssignmentFailureReason.CATEGORY_UNMAPPED
        );
        verify(ticket).setStatus(TicketStatus.OPEN);
        assertProcessedResult("UNASSIGNED_CATEGORY_UNMAPPED");
    }

    @Test
    void offShiftKeepsTicketOpenAndRecordsReason() {
        service.applyDecision(
                unassignedEvent(RoutingOutcome.OFF_SHIFT)
        );

        verify(ticket).setAssignmentFailureReason(
                AssignmentFailureReason.NO_AGENT_ON_SHIFT
        );
        verify(ticket).setStatus(TicketStatus.OPEN);
        assertProcessedResult("UNASSIGNED_OFF_SHIFT");
    }

    @Test
    void atCapacityOutcomeKeepsTicketOpenAndRecordsReason() {
        service.applyDecision(
                unassignedEvent(RoutingOutcome.AT_CAPACITY)
        );

        verify(ticket).setAssignmentFailureReason(
                AssignmentFailureReason.ALL_AGENTS_AT_CAPACITY
        );
        verify(ticket).setStatus(TicketStatus.OPEN);
        assertProcessedResult("UNASSIGNED_AT_CAPACITY");
    }

    @Test
    void nullEventIsRejected() {
        assertThrows(
                IllegalArgumentException.class,
                () -> service.applyDecision(null)
        );

        verifyNoInteractions(
                ticketRepository,
                userRepository,
                processedEventRepository
        );
    }
}
