package com.runtimerangers.routing.client;

import com.runtimerangers.routing.exception.BadRequestException;
import com.runtimerangers.routing.exception.ForbiddenException;
import com.runtimerangers.routing.exception.ResourceNotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;

@Component
public class TicketBackendClient {

    private final RestClient restClient;

    public TicketBackendClient(@Value("${ticket.backend.base-url}") String backendUrl) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofSeconds(5));
        this.restClient = RestClient.builder()
                .baseUrl(backendUrl)
                .requestFactory(requestFactory)
                .build();
    }

    public void verifyCategoryExists(Long categoryId) {
        String token = requireBearerToken();
        try {
            List<CategoryRef> categories = restClient.get()
                    .uri("/api/categories")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});

            boolean exists = categories != null && categories.stream()
                    .anyMatch(c -> categoryId.equals(c.id()));
            if (!exists) {
                throw new ResourceNotFoundException("Category not found with id: " + categoryId);
            }
        } catch (RestClientResponseException ex) {
            translateAuthOrBackendError(ex, "Category verification failed in ticket backend");
        } catch (ResourceAccessException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Cannot connect to ticket backend");
        }
    }

    public void verifyAgent(Long agentId) {
        String token = requireBearerToken();
        try {
            restClient.get()
                    .uri("/api/admin/agents/{agentId}/verify", agentId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().value() == 404) {
                throw new ResourceNotFoundException("Agent not found or user does not have AGENT role: " + agentId);
            }
            if (ex.getStatusCode().value() == 400) {
                throw new BadRequestException("Agent account is disabled: " + agentId);
            }
            translateAuthOrBackendError(ex, "Agent verification failed in ticket backend");
        } catch (ResourceAccessException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Cannot connect to ticket backend");
        }
    }

    private String requireBearerToken() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof Jwt jwt)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated JWT not found");
        }
        return jwt.getTokenValue();
    }

    private void translateAuthOrBackendError(RestClientResponseException ex, String fallback) {
        int status = ex.getStatusCode().value();
        if (status == 401) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication failed in ticket backend");
        }
        if (status == 403) {
            throw new ForbiddenException("Access denied by ticket backend");
        }
        if (status == 404) {
            throw new ResourceNotFoundException(fallback);
        }
        throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, fallback);
    }

    public record CategoryRef(Long id, String name) {
    }

    public void updateAgentCapacity(Long agentId, Integer maxCapacity) {
        String token = requireBearerToken();

        try {
            restClient.put()
                    .uri("/api/admin/agents/{agentId}/capacity", agentId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("maxCapacity", maxCapacity))
                    .retrieve()
                    .toBodilessEntity();

        } catch (RestClientResponseException ex) {
            translateAuthOrBackendError(
                    ex,
                    "Agent capacity update failed in ticket backend"
            );
        } catch (ResourceAccessException ex) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Cannot connect to ticket backend"
            );
        }
    }
}
