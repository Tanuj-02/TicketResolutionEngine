package com.runtimerangers.ticketresolutionengine.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI ticketApi() {
        Info info = new Info()
                .title("Ticket Resolution Engine API")
                .version("1.0")
                .description("Login first, then paste your access token into Authorize. "
                        + "QUERY /api/tickets/solved is for admins. "
                        + "QUERY /api/tickets/{ticketId}/suggestion is for the owner, assigned agent, or admin. "
                        + "Both accept a JSON body such as {\"categoryId\":3}. "
                        + "The installed Swagger UI cannot execute QUERY; use Postman or curl.");

        SecurityScheme jwt = new SecurityScheme()
                .type(SecurityScheme.Type.HTTP)
                .scheme("bearer")
                .bearerFormat("JWT");

        Components components = new Components().addSecuritySchemes("bearerAuth", jwt);

        return new OpenAPI().info(info).components(components);
    }
}
