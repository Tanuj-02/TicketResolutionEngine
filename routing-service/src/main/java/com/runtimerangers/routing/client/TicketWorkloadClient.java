package com.runtimerangers.routing.client;

import com.runtimerangers.routing.dto.AgentWorkloadResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

@Component
public class TicketWorkloadClient {

    private final RestClient restClient;

    public TicketWorkloadClient(
            @Value("${ticket-service.base-url}") String baseUrl
    ) {
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .build();
    }

    public List<AgentWorkloadResponse> getWorkloads(
            List<Long> agentIds,
            String authorization
    ) {
        List<AgentWorkloadResponse> response = restClient.post()
                .uri("/api/admin/agents/workload/lookup")
                .header(HttpHeaders.AUTHORIZATION, authorization)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("agentIds", agentIds))
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});

        return response == null ? List.of() : response;
    }
}