package com.runtimerangers.routing.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaTopics {
    public static final String CREATED = "ticket.created";
    public static final String DECIDED = "routing.decided";

    @Bean
    NewTopic ticketCreatedTopic() {
        return TopicBuilder.name(CREATED).partitions(1).replicas(1).build();
    }

    @Bean
    NewTopic routingDecidedTopic() {
        return TopicBuilder.name(DECIDED).partitions(1).replicas(1).build();
    }
}
