package com.runtimerangers.routing.client;

import com.runtimerangers.routing.dto.AgentWorkloadResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;
import java.time.Duration;

@Component
public class TicketWorkloadClient {

    private final RestClient restClient;
    private final String serviceToken;

    public TicketWorkloadClient(
            @Value("${ticket-service.base-url}") String baseUrl,
            @Value("${routing.service-token:}") String serviceToken
    ) {
        var requests = new SimpleClientHttpRequestFactory();
        requests.setConnectTimeout(Duration.ofSeconds(2));
        requests.setReadTimeout(Duration.ofSeconds(5));
        this.restClient = RestClient.builder().baseUrl(baseUrl).requestFactory(requests).build();
        this.serviceToken = serviceToken;
    }

    public List<AgentWorkloadResponse> getWorkloads(List<Long> agentIds) {
        if (serviceToken.length() < 32) {
            throw new IllegalStateException("ROUTING_SERVICE_TOKEN must contain at least 32 characters");
        }
        return restClient.post()
                .uri("/api/internal/routing/agents/workload")
                .header("X-Routing-Service-Token", serviceToken)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("agentIds", agentIds))
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});

        return response == null ? List.of() : response;
    }
}