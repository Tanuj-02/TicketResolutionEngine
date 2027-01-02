package com.runtimerangers.ticketresolutionengine.service;

import com.runtimerangers.ticketresolutionengine.dto.request.CreateTicketRequest;
import com.runtimerangers.ticketresolutionengine.dto.request.ResolutionRequest;
import com.runtimerangers.ticketresolutionengine.dto.request.StatusUpdateRequest;
import com.runtimerangers.ticketresolutionengine.dto.response.AgentTicketResponse;
import com.runtimerangers.ticketresolutionengine.entity.Ticket;
import com.runtimerangers.ticketresolutionengine.entity.TicketCategory;
import com.runtimerangers.ticketresolutionengine.entity.User;
import com.runtimerangers.ticketresolutionengine.entity.outbox.OutboxEvent;
import com.runtimerangers.ticketresolutionengine.enums.Priority;
import com.runtimerangers.ticketresolutionengine.enums.Role;
import com.runtimerangers.ticketresolutionengine.enums.TicketStatus;
import com.runtimerangers.ticketresolutionengine.event.TicketResolved;
import com.runtimerangers.ticketresolutionengine.exception.BadRequestException;
import com.runtimerangers.ticketresolutionengine.mapper.TicketMapper;
import com.runtimerangers.ticketresolutionengine.repository.OutboxEventRepository;
import com.runtimerangers.ticketresolutionengine.repository.TicketCategoryRepository;
import com.runtimerangers.ticketresolutionengine.repository.TicketRepository;
import com.runtimerangers.ticketresolutionengine.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TicketResolutionOutboxTest {

    @Mock
    private TicketRepository ticketRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private TicketCategoryRepository categoryRepository;

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @Test
    void createTicket_savesTicketAndCreatedOutboxEventTogether() {
        TicketOutboxService outboxService = new TicketOutboxService(outboxEventRepository, new ObjectMapper());
        ReflectionTestUtils.setField(outboxService, "topic", "ticket.created");
        ReflectionTestUtils.setField(outboxService, "resolvedTopic", "ticket.resolved");

        TicketService ticketService = new TicketService(
                ticketRepository, userRepository, categoryRepository, new TicketMapper(), outboxService
        );

        User creator = User.builder().id(10L).username("emp1").email("emp1@test.com").password("p").role(Role.USER).build();
        TicketCategory category = new TicketCategory(5L, "Network", "Wi-Fi");

        when(userRepository.findByEmail("emp1@test.com")).thenReturn(Optional.of(creator));
        when(categoryRepository.findById(5L)).thenReturn(Optional.of(category));
        when(ticketRepository.save(any(Ticket.class))).thenAnswer(inv -> {
            Ticket t = inv.getArgument(0);
            t.setId(42L);
            return t;
        });

        ticketService.createTicket(new CreateTicketRequest("Wi-Fi down", "No access", 5L, Priority.HIGH), "emp1@test.com");

        ArgumentCaptor<OutboxEvent> captor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxEventRepository).save(captor.capture());
        assertEquals("ticket.created", captor.getValue().getTopic());
        assertEquals("42", captor.getValue().getMessageKey());
    }

    @Test
    void provideResolution_updatesResolvedAtAndSavesTicketResolvedOutboxEvent() {
        ObjectMapper mapper = new ObjectMapper();
        TicketOutboxService outboxService = new TicketOutboxService(outboxEventRepository, mapper);
        ReflectionTestUtils.setField(outboxService, "topic", "ticket.created");
        ReflectionTestUtils.setField(outboxService, "resolvedTopic", "ticket.resolved");

        AgentService agentService = new AgentService(ticketRepository, outboxService);

        User agent = User.builder().id(17L).username("agent1").email("a@test.com").password("p").role(Role.AGENT).build();
        User creator = User.builder().id(10L).username("emp1").email("e@test.com").password("p").role(Role.USER).build();
        Ticket ticket = new Ticket("Wi-Fi", "Desc", new TicketCategory(5L, "Net", "Net"), Priority.HIGH, creator);
        ticket.setId(42L);
        ticket.setTicketCode("IT-42");
        ticket.setAssignedAgent(agent);
        ticket.setStatus(TicketStatus.IN_PROGRESS);

        when(ticketRepository.findByIdAndAssignedAgentIdForUpdate(42L, 17L)).thenReturn(Optional.of(ticket));
        when(ticketRepository.save(any(Ticket.class))).thenAnswer(inv -> inv.getArgument(0));

        AgentTicketResponse response = agentService.provideResolution(17L, 42L, new ResolutionRequest("  Reset router  "));

        assertEquals(TicketStatus.RESOLVED, response.status());
        assertEquals("Reset router", response.resolution());
        assertNotNull(ticket.getResolvedAt());

        ArgumentCaptor<OutboxEvent> captor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxEventRepository).save(captor.capture());
        OutboxEvent savedEvent = captor.getValue();
        assertEquals("ticket.resolved", savedEvent.getTopic());
        assertEquals("42", savedEvent.getMessageKey());

        TicketResolved payload = mapper.readValue(savedEvent.getPayload(), TicketResolved.class);
        assertNotNull(payload.eventId());
        assertEquals(42L, payload.ticketId());
        assertEquals(ticket.getResolvedAt(), payload.resolvedAt());
    }

    @Test
    void updateStatusToResolved_usesCommonResolutionPathAndPublishesEvent() {
        TicketOutboxService outboxService = new TicketOutboxService(outboxEventRepository, new ObjectMapper());
        ReflectionTestUtils.setField(outboxService, "topic", "ticket.created");
        ReflectionTestUtils.setField(outboxService, "resolvedTopic", "ticket.resolved");

        AgentService agentService = new AgentService(ticketRepository, outboxService);

        User agent = User.builder().id(17L).username("agent1").email("a@test.com").password("p").role(Role.AGENT).build();
        User creator = User.builder().id(10L).username("emp1").email("e@test.com").password("p").role(Role.USER).build();
        Ticket ticket = new Ticket("Wi-Fi", "Desc", new TicketCategory(5L, "Net", "Net"), Priority.HIGH, creator);
        ticket.setId(42L);
        ticket.setAssignedAgent(agent);
        ticket.setResolution("Fixed DNS");
        ticket.setStatus(TicketStatus.IN_PROGRESS);

        when(ticketRepository.findByIdAndAssignedAgentIdForUpdate(42L, 17L)).thenReturn(Optional.of(ticket));
        when(ticketRepository.save(any(Ticket.class))).thenAnswer(inv -> inv.getArgument(0));

        AgentTicketResponse response = agentService.updateStatus(17L, 42L, new StatusUpdateRequest(TicketStatus.RESOLVED));

        assertEquals(TicketStatus.RESOLVED, response.status());
        assertNotNull(ticket.getResolvedAt());
        verify(outboxEventRepository, times(1)).save(any(OutboxEvent.class));
    }

    @Test
    void repeatedResolution_throwsAndDoesNotProduceDuplicateEvent() {
        TicketOutboxService outboxService = mock(TicketOutboxService.class);
        AgentService agentService = new AgentService(ticketRepository, outboxService);

        Ticket ticket = new Ticket("Wi-Fi", "Desc", new TicketCategory(5L, "Net", "Net"), Priority.HIGH,
                User.builder().id(10L).build());
        ticket.setId(42L);
        ticket.setStatus(TicketStatus.RESOLVED);
        ticket.setResolvedAt(Instant.parse("2026-12-27T06:00:00Z"));

        when(ticketRepository.findByIdAndAssignedAgentIdForUpdate(42L, 17L)).thenReturn(Optional.of(ticket));

        assertThrows(BadRequestException.class,
                () -> agentService.provideResolution(17L, 42L, new ResolutionRequest("Another resolution")));
        assertThrows(BadRequestException.class,
                () -> agentService.updateStatus(17L, 42L, new StatusUpdateRequest(TicketStatus.RESOLVED)));

        verifyNoInteractions(outboxService);
        verify(ticketRepository, never()).save(any());
    }

    @Test
    void failedOutboxPersistence_propagatesExceptionSoTransactionRollsBack() {
        TicketOutboxService outboxService = new TicketOutboxService(outboxEventRepository, new ObjectMapper());
        ReflectionTestUtils.setField(outboxService, "topic", "ticket.created");
        ReflectionTestUtils.setField(outboxService, "resolvedTopic", "ticket.resolved");

        AgentService agentService = new AgentService(ticketRepository, outboxService);

        Ticket ticket = new Ticket("Wi-Fi", "Desc", new TicketCategory(5L, "Net", "Net"), Priority.HIGH,
                User.builder().id(10L).build());
        ticket.setId(42L);
        ticket.setStatus(TicketStatus.IN_PROGRESS);

        when(ticketRepository.findByIdAndAssignedAgentIdForUpdate(42L, 17L)).thenReturn(Optional.of(ticket));
        when(ticketRepository.save(any(Ticket.class))).thenAnswer(inv -> inv.getArgument(0));
        when(outboxEventRepository.save(any(OutboxEvent.class)))
                .thenThrow(new IllegalStateException("Outbox DB failure"));

        assertThrows(IllegalStateException.class,
                () -> agentService.provideResolution(17L, 42L, new ResolutionRequest("Fixed")));
    }

    @Test
    void resolutionAfterClosure_throwsAndDoesNotEmitEvent() {
        TicketOutboxService outboxService = mock(TicketOutboxService.class);
        AgentService agentService = new AgentService(ticketRepository, outboxService);

        Instant originalResolvedAt = Instant.parse("2026-12-28T06:00:00Z");
        Ticket ticket = new Ticket("Wi-Fi", "Desc", new TicketCategory(5L, "Net", "Net"), Priority.HIGH,
                User.builder().id(10L).build());
        ticket.setId(42L);
        ticket.setStatus(TicketStatus.CLOSED);
        ticket.setResolution("Fixed earlier");
        ticket.setResolvedAt(originalResolvedAt);

        when(ticketRepository.findByIdAndAssignedAgentIdForUpdate(42L, 17L)).thenReturn(Optional.of(ticket));

        assertThrows(BadRequestException.class,
                () -> agentService.provideResolution(17L, 42L, new ResolutionRequest("Second fix")));
        assertThrows(BadRequestException.class,
                () -> agentService.updateStatus(17L, 42L, new StatusUpdateRequest(TicketStatus.RESOLVED)));

        assertEquals(originalResolvedAt, ticket.getResolvedAt());
        verifyNoInteractions(outboxService);
        verify(ticketRepository, never()).save(any());
    }

    @Test
    void closingResolvedTicket_preservesResolvedAtAndDoesNotEmitSecondResolvedEvent() {
        TicketOutboxService outboxService = mock(TicketOutboxService.class);
        AgentService agentService = new AgentService(ticketRepository, outboxService);

        Instant originalResolvedAt = Instant.parse("2026-12-28T06:00:00Z");
        Ticket ticket = new Ticket("Wi-Fi", "Desc", new TicketCategory(5L, "Net", "Net"), Priority.HIGH,
                User.builder().id(10L).build());
        ticket.setId(42L);
        ticket.setStatus(TicketStatus.RESOLVED);
        ticket.setResolution("Fixed earlier");
        ticket.setResolvedAt(originalResolvedAt);

        when(ticketRepository.findByIdAndAssignedAgentIdForUpdate(42L, 17L)).thenReturn(Optional.of(ticket));
        when(ticketRepository.save(any(Ticket.class))).thenAnswer(inv -> inv.getArgument(0));

        AgentTicketResponse response = agentService.updateStatus(17L, 42L, new StatusUpdateRequest(TicketStatus.CLOSED));

        assertEquals(TicketStatus.CLOSED, response.status());
        assertEquals(originalResolvedAt, ticket.getResolvedAt());
        verifyNoInteractions(outboxService);
    }
}
