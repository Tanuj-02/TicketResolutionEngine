package com.runtimerangers.sla.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class SlaConfig {

    @Bean
    public Clock utcClock() {
        return Clock.systemUTC();
    }
}
