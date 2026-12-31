package com.runtimerangers.ticketresolutionengine.service;

import com.runtimerangers.ticketresolutionengine.dto.response.RoutingRetryResponse;
import com.runtimerangers.ticketresolutionengine.entity.Ticket;
import com.runtimerangers.ticketresolutionengine.entity.TicketCategory;
import com.runtimerangers.ticketresolutionengine.entity.User;
import com.runtimerangers.ticketresolutionengine.entity.outbox.OutboxEvent;
import com.runtimerangers.ticketresolutionengine.enums.AssignmentFailureReason;
import com.runtimerangers.ticketresolutionengine.enums.Priority;
import com.runtimerangers.ticketresolutionengine.enums.TicketStatus;
import com.runtimerangers.ticketresolutionengine.event.TicketCreated;
import com.runtimerangers.ticketresolutionengine.repository.OutboxEventRepository;
import com.runtimerangers.ticketresolutionengine.repository.TicketRepository;
import com.runtimerangers.ticketresolutionengine.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.ObjectMapper;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminRoutingRetryOutboxTest {

    @Mock
    private TicketRepository ticketRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @Test
    void retryRouting_persistsNewTicketCreatedEventInOutbox() {
        ObjectMapper mapper = new ObjectMapper();
        TicketOutboxService outboxService = new TicketOutboxService(outboxEventRepository, mapper);
        ReflectionTestUtils.setField(outboxService, "topic", "ticket.created");
        ReflectionTestUtils.setField(outboxService, "resolvedTopic", "ticket.resolved");

        AdminService adminService = new AdminService(ticketRepository, userRepository, outboxService);

        Ticket ticket = new Ticket(
                "VPN failed",
                "Cannot connect",
                new TicketCategory(5L, "Network", "Net"),
                Priority.HIGH,
                User.builder().id(10L).build()
        );
        ticket.setId(42L);
        ticket.setTicketCode("IT-42");
        ticket.setStatus(TicketStatus.OPEN);
        ticket.setAssignmentFailureReason(AssignmentFailureReason.NO_SKILL_MATCH);

        when(ticketRepository.findByIdForUpdate(42L)).thenReturn(Optional.of(ticket));

        RoutingRetryResponse response = adminService.retryRouting(42L);

        assertTrue(response.retryAccepted());
        assertNotNull(response.retryEventId());
        assertEquals(AssignmentFailureReason.NO_SKILL_MATCH, response.assignmentFailureReason());

        ArgumentCaptor<OutboxEvent> captor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxEventRepository).save(captor.capture());

        OutboxEvent outboxEvent = captor.getValue();
        assertEquals("ticket.created", outboxEvent.getTopic());
        assertEquals("42", outboxEvent.getMessageKey());
        assertEquals(response.retryEventId(), outboxEvent.getEventId());

        TicketCreated payload = mapper.readValue(outboxEvent.getPayload(), TicketCreated.class);
        assertEquals(response.retryEventId(), payload.eventId());
        assertEquals(42L, payload.ticketId());
        assertEquals(5L, payload.categoryId());
        assertEquals("HIGH", payload.priority());
    }

    @Test
    void retryRouting_secondIntentionalRetryGeneratesDifferentEventId() {
        TicketOutboxService outboxService = new TicketOutboxService(outboxEventRepository, new ObjectMapper());
        ReflectionTestUtils.setField(outboxService, "topic", "ticket.created");

        Ticket ticket = new Ticket(
                "VPN failed",
                "Cannot connect",
                new TicketCategory(5L, "Network", "Net"),
                Priority.HIGH,
                User.builder().id(10L).build()
        );
        ticket.setId(42L);

        var firstId = outboxService.saveTicketCreatedRetryEvent(ticket);
        var secondId = outboxService.saveTicketCreatedRetryEvent(ticket);

        assertNotNull(firstId);
        assertNotNull(secondId);
        assertNotEquals(firstId, secondId);
        verify(outboxEventRepository, times(2)).save(any(OutboxEvent.class));
    }

    @Test
    void retryRouting_outboxPersistenceFailurePropagatesForTransactionRollback() {
        TicketOutboxService outboxService = new TicketOutboxService(outboxEventRepository, new ObjectMapper());
        ReflectionTestUtils.setField(outboxService, "topic", "ticket.created");

        AdminService adminService = new AdminService(ticketRepository, userRepository, outboxService);

        Ticket ticket = new Ticket(
                "VPN failed",
                "Cannot connect",
                new TicketCategory(5L, "Network", "Net"),
                Priority.HIGH,
                User.builder().id(10L).build()
        );
        ticket.setId(42L);
        ticket.setStatus(TicketStatus.OPEN);

        when(ticketRepository.findByIdForUpdate(42L)).thenReturn(Optional.of(ticket));
        when(outboxEventRepository.save(any(OutboxEvent.class)))
                .thenThrow(new IllegalStateException("Outbox DB unavailable"));

        assertThrows(IllegalStateException.class, () -> adminService.retryRouting(42L));
    }
}
