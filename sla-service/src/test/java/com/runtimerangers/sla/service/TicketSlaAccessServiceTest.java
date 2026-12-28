package com.runtimerangers.sla.service;

import com.runtimerangers.sla.client.TicketAccessClient;
import com.runtimerangers.sla.client.TicketAccessClient.TicketAccessInfo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TicketSlaAccessServiceTest {

    @Mock
    private TicketAccessClient ticketAccessClient;

    @InjectMocks
    private TicketSlaAccessService accessService;

    private Jwt jwt(Long userId, String role) {
        return new Jwt(
                "signed-token",
                Instant.now(),
                Instant.now().plusSeconds(3600),
                Map.of("alg", "HS256"),
                Map.of("userId", userId, "role", role)
        );
    }

    @Test
    void allowsTicketOwner() {
        when(ticketAccessClient.getTicketAccess(42L, "signed-token"))
                .thenReturn(new TicketAccessInfo(42L, 10L, 20L));

        assertThatCode(() -> accessService.verifyCanReadTicketSla(42L, jwt(10L, "USER")))
                .doesNotThrowAnyException();
    }

    @Test
    void allowsAssignedAgent() {
        when(ticketAccessClient.getTicketAccess(42L, "signed-token"))
                .thenReturn(new TicketAccessInfo(42L, 10L, 20L));

        assertThatCode(() -> accessService.verifyCanReadTicketSla(42L, jwt(20L, "AGENT")))
                .doesNotThrowAnyException();
    }

    @Test
    void allowsAdministrator() {
        when(ticketAccessClient.getTicketAccess(42L, "signed-token"))
                .thenReturn(new TicketAccessInfo(42L, 10L, 20L));

        assertThatCode(() -> accessService.verifyCanReadTicketSla(42L, jwt(1L, "ADMIN")))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsUnrelatedUserAndUnassignedAgentWith403() {
        when(ticketAccessClient.getTicketAccess(42L, "signed-token"))
                .thenReturn(new TicketAccessInfo(42L, 10L, 20L));

        assertThatThrownBy(() -> accessService.verifyCanReadTicketSla(42L, jwt(99L, "USER")))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);

        assertThatThrownBy(() -> accessService.verifyCanReadTicketSla(42L, jwt(88L, "AGENT")))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void rejectsMissingJwtOrClaimsWith401WithoutCallingBackend() {
        assertThatThrownBy(() -> accessService.verifyCanReadTicketSla(42L, null))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);

        Jwt missingRole = new Jwt(
                "signed-token",
                Instant.now(),
                Instant.now().plusSeconds(3600),
                Map.of("alg", "HS256"),
                Map.of("userId", 10L)
        );
        assertThatThrownBy(() -> accessService.verifyCanReadTicketSla(42L, missingRole))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);

        verifyNoInteractions(ticketAccessClient);
    }

    @Test
    void propagatesMissingTicketAndBackendUnavailableErrors() {
        when(ticketAccessClient.getTicketAccess(404L, "signed-token"))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Ticket not found."));

        assertThatThrownBy(() -> accessService.verifyCanReadTicketSla(404L, jwt(1L, "ADMIN")))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);

        when(ticketAccessClient.getTicketAccess(503L, "signed-token"))
                .thenThrow(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Cannot connect to ticket backend."));

        assertThatThrownBy(() -> accessService.verifyCanReadTicketSla(503L, jwt(1L, "ADMIN")))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    }
}
