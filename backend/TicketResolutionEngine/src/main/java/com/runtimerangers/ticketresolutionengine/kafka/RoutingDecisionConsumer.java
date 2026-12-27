package com.runtimerangers.ticketresolutionengine.kafka;

import com.runtimerangers.ticketresolutionengine.event.RoutingDecided;
import com.runtimerangers.ticketresolutionengine.service.RoutingDecisionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class RoutingDecisionConsumer {

    private static final Logger log = LoggerFactory.getLogger(RoutingDecisionConsumer.class);

    private final ObjectMapper objectMapper;
    private final RoutingDecisionService routingDecisionService;

    public RoutingDecisionConsumer(
            ObjectMapper objectMapper,
            RoutingDecisionService routingDecisionService
    ) {
        this.objectMapper = objectMapper;
        this.routingDecisionService = routingDecisionService;
    }

    @KafkaListener(
            topics = "${app.kafka.topics.routing-decided}",
            groupId = "${spring.kafka.consumer.group-id}"
    )
    public void consume(String payload) throws Exception {
        RoutingDecided event = objectMapper.readValue(payload, RoutingDecided.class);
        log.info("Received routing.decided eventId={} ticketId={} outcome={}",
                event.eventId(), event.ticketId(), event.outcome());

        // Do not swallow exceptions here. The listener container must see failures
        // so the configured retry/DLT policy can handle them.
        routingDecisionService.applyDecision(event);
    }
}
