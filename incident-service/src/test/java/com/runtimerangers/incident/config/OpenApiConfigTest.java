package com.runtimerangers.incident.config;

import static org.assertj.core.api.Assertions.assertThat;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.junit.jupiter.api.Test;

class OpenApiConfigTest {

    @Test
    void configuresMetadataAndJwtBearerSecurity() {
        OpenApiConfig config = new OpenApiConfig();
        OpenAPI openApi = config.incidentServiceOpenApi();

        assertThat(openApi.getInfo().getTitle()).isEqualTo("Incident Management Service API");
        assertThat(openApi.getInfo().getVersion()).isEqualTo("1.0");
        assertThat(openApi.getComponents().getSecuritySchemes())
                .containsKey(OpenApiConfig.SECURITY_SCHEME_NAME);

        SecurityScheme scheme = openApi.getComponents()
                .getSecuritySchemes()
                .get(OpenApiConfig.SECURITY_SCHEME_NAME);
        assertThat(scheme.getType()).isEqualTo(SecurityScheme.Type.HTTP);
        assertThat(scheme.getScheme()).isEqualTo("bearer");
        assertThat(scheme.getBearerFormat()).isEqualTo("JWT");
        assertThat(openApi.getSecurity())
                .anyMatch(req -> req.containsKey(OpenApiConfig.SECURITY_SCHEME_NAME));
    }
}
