package com.runtimerangers.ticketresolutionengine.filters;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.*;

class RoutingServiceAuthenticationFilterTest {

    private static final String TOKEN = "a-long-secret-used-only-by-the-routing-service";

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void validTokenAuthenticatesOnlyInternalWorkloadEndpoint() throws Exception {
        var filter = new RoutingServiceAuthenticationFilter(TOKEN);
        var internal = new MockHttpServletRequest("POST", "/api/internal/routing/agents/workload");
        internal.addHeader("X-Routing-Service-Token", TOKEN);

        filter.doFilter(internal, new MockHttpServletResponse(), new MockFilterChain());

        var auth = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(auth);
        assertEquals("routing-service", auth.getName());
        assertEquals("ROLE_ROUTING_SERVICE", auth.getAuthorities().iterator().next().getAuthority());

        SecurityContextHolder.clearContext();
        var admin = new MockHttpServletRequest("GET", "/api/admin/agents/workload");
        admin.addHeader("X-Routing-Service-Token", TOKEN);
        filter.doFilter(admin, new MockHttpServletResponse(), new MockFilterChain());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void missingWrongOrUnconfiguredTokenDoesNotAuthenticate() throws Exception {
        for (String configured : new String[]{TOKEN, ""}) {
            for (String supplied : new String[]{"wrong-token", ""}) {
                SecurityContextHolder.clearContext();
                var request = new MockHttpServletRequest("POST", "/api/internal/routing/agents/workload");
                if (!supplied.isEmpty()) request.addHeader("X-Routing-Service-Token", supplied);
                new RoutingServiceAuthenticationFilter(configured)
                        .doFilter(request, new MockHttpServletResponse(), new MockFilterChain());
                assertNull(SecurityContextHolder.getContext().getAuthentication());
            }
        }
    }
}
