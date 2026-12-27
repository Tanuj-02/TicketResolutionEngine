package com.runtimerangers.sla.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class Topics {
    @Bean
    NewTopic ticketCreated() { return TopicBuilder.name("ticket.created").partitions(1).replicas(1).build(); }
    @Bean
    NewTopic ticketResolved() { return TopicBuilder.name("ticket.resolved").partitions(1).replicas(1).build(); }
}
