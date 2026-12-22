package com.runtimerangers.incident.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.SecureRandom;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class IncidentApplicationSwaggerIntegrationTest {

    @LocalServerPort
    private int port;

    @DynamicPropertySource
    static void configureTestProperties(DynamicPropertyRegistry registry) {
        byte[] keyBytes = new byte[32];
        new SecureRandom().nextBytes(keyBytes);
        String testJwtSecret = Base64.getEncoder().encodeToString(keyBytes);

        registry.add("spring.datasource.url",
                () -> "jdbc:h2:mem:incident_swagger_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=false");
        registry.add("spring.datasource.driver-class-name", () -> "org.h2.Driver");
        registry.add("spring.datasource.username", () -> "sa");
        registry.add("spring.datasource.password", () -> "");
        registry.add("spring.flyway.enabled", () -> "false");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
        registry.add("spring.jpa.properties.hibernate.jdbc.time_zone", () -> "UTC");
        registry.add("jwt.secret", () -> testJwtSecret);
    }

    @Test
    void exposesSwaggerUiAndOpenApiDocsAndProtectsTimelineEndpoint() throws Exception {
        HttpClient client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();

        HttpResponse<String> apiDocs = client.send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/v3/api-docs")).GET().build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(apiDocs.statusCode()).isEqualTo(200);
        assertThat(apiDocs.body()).contains("Incident Management Service API");
        assertThat(apiDocs.body()).contains("/api/incidents/{incidentId}/activities");
        assertThat(apiDocs.body()).contains("bearerAuth");
        assertThat(apiDocs.body()).contains("ErrorResponse");

        HttpResponse<String> swaggerUi = client.send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/swagger-ui/index.html")).GET().build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(swaggerUi.statusCode()).isEqualTo(200);
        assertThat(swaggerUi.body()).contains("Swagger UI");

        HttpResponse<String> unauthTimeline = client.send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/incidents/1/activities"))
                        .GET().build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(unauthTimeline.statusCode()).isEqualTo(401);
        assertThat(unauthTimeline.body()).contains("\"status\":401");
    }
}
