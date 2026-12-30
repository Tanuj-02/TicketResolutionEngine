
package com.runtimerangers.routing.service;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.Map;

@Component
public class ServiceTokenProvider {

    private final RestClient restClient;
    private final String email;
    private final String password;

    private String cachedToken;
    private Instant expiresAt = Instant.EPOCH;

    public ServiceTokenProvider(
            @Value("${ticket.backend.base-url}") String baseUrl,
            @Value("${routing.auth.email}") String email,
            @Value("${routing.auth.password}") String password) {

        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .build();

        this.email = email;
        this.password = password;
    }

    public synchronized String getAuthorizationHeader() {

        if (cachedToken != null &&
                Instant.now().isBefore(expiresAt)) {
            return "Bearer " + cachedToken;
        }

        LoginResponse response = restClient.post()
                .uri("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "email", email,
                        "password", password
                ))
                .retrieve()
                .body(LoginResponse.class);

        if (response == null ||
                response.accessToken() == null ||
                response.accessToken().isBlank()) {
            throw new IllegalStateException(
                    "Backend authentication failed: access token missing");
        }

        cachedToken = response.accessToken();

        long expiresIn = response.expiresIn() == null
                ? 300
                : response.expiresIn();

        expiresAt = Instant.now().plusSeconds(
                Math.max(1, expiresIn - 60));

        String tokenType = response.tokenType() == null
                ? "Bearer"
                : response.tokenType();

        return tokenType + " " + cachedToken;
    }

    private record LoginResponse(
            String accessToken,
            String tokenType,
            Long expiresIn
    ) {}
}

