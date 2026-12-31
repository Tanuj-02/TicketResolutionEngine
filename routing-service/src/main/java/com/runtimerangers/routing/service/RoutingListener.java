package com.runtimerangers.routing.service;

import com.runtimerangers.routing.config.KafkaTopics;
import com.runtimerangers.routing.entity.RoutingAttempt;
import com.runtimerangers.routing.entity.RoutingOutcome;
import com.runtimerangers.routing.event.RoutingDecided;
import com.runtimerangers.routing.event.TicketCreated;
import com.runtimerangers.routing.repository.RoutingAttemptRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import java.util.UUID;

@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "routing.selection-enabled", havingValue = "true")
public class RoutingListener {
    private final ObjectMapper json;
    private final AgentSelection selection;
    private final RoutingAttemptRepository attempts;
    private final KafkaTemplate<String, String> kafka;

    @KafkaListener(topics = KafkaTopics.CREATED)
    public void route(String payload) throws Exception {
        TicketCreated ticket = json.readValue(payload, TicketCreated.class);
        String id = ticket.eventId().toString();
        RoutingAttempt attempt = attempts.findById(id).orElseGet(() -> decide(ticket));
        if (attempt.getTicketId() != ticket.ticketId()) {
            throw new IllegalArgumentException("Event ID reused for another ticket");
        }
        RoutingDecided result = new RoutingDecided(UUID.fromString(id), attempt.getTicketId(),
                attempt.getOutcome(), attempt.getSelectedAgentId(), attempt.getDecidedAt(),
                attempt.getSelectedCapacity());
        kafka.send(KafkaTopics.DECIDED, Long.toString(ticket.ticketId()), json.writeValueAsString(result)).get();
    }

    private RoutingAttempt decide(TicketCreated ticket) {
        RoutingDecided result = selection.select(ticket);
        if (!result.eventId().equals(ticket.eventId()) || result.ticketId() != ticket.ticketId()) {
            throw new IllegalArgumentException("Decision must match the input event and ticket");
        }
        if (result.outcome() == RoutingOutcome.SELECTED
                && result.selectedCapacity() == null) {
            throw new IllegalArgumentException("Selected decision must include agent capacity");
        }
        RoutingAttempt attempt = new RoutingAttempt();
        attempt.setEventId(ticket.eventId().toString());
        attempt.setTicketId(ticket.ticketId());
        attempt.setOutcome(result.outcome());
        attempt.setSelectedAgentId(result.selectedAgentId());
        attempt.setSelectedCapacity(result.selectedCapacity());
        attempt.setDecidedAt(result.decidedAt());
        return attempts.saveAndFlush(attempt);
    }
}
