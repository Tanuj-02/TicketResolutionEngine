package com.runtimerangers.routing.client;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class TicketWorkloadClientTest {

    @Test
    void sendsScopedCredentialAndRequestedAgentIds() throws Exception {
        var path = new AtomicReference<String>();
        var credential = new AtomicReference<String>();
        var body = new AtomicReference<String>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/internal/routing/agents/workload", exchange -> {
            path.set(exchange.getRequestURI().getPath());
            credential.set(exchange.getRequestHeaders().getFirst("X-Routing-Service-Token"));
            body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] response = "[{\"agentId\":7,\"agentName\":\"Aarav\",\"activeTickets\":2,\"maxCapacity\":3,\"freeSlots\":1,\"available\":true}]"
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, response.length);
            try (var output = exchange.getResponseBody()) { output.write(response); }
        });
        server.start();
        try {
            String token = "a-secret-with-at-least-thirty-two-characters";
            var client = new TicketWorkloadClient("http://127.0.0.1:" + server.getAddress().getPort(), token);

            var rows = client.getWorkloads(List.of(7L));

            assertEquals("/api/internal/routing/agents/workload", path.get());
            assertEquals(token, credential.get());
            assertTrue(body.get().contains("\"agentIds\":[7]"));
            assertEquals(7L, rows.getFirst().agentId());
            assertEquals(2L, rows.getFirst().activeTickets());
            assertEquals(3, rows.getFirst().maxCapacity());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void refusesToCallBackendWithoutConfiguredCredential() {
        var client = new TicketWorkloadClient("http://127.0.0.1:1", "");
        assertThrows(IllegalStateException.class, () -> client.getWorkloads(List.of(7L)));
    }

    @Test
    void returnsEmptyListWhenBackendHasNoBody() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/internal/routing/agents/workload", exchange -> {
            exchange.getRequestBody().close();
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
        });
        server.start();
        try {
            var client = new TicketWorkloadClient(
                    "http://127.0.0.1:" + server.getAddress().getPort(),
                    "a-secret-with-at-least-thirty-two-characters"
            );
            assertEquals(List.of(), client.getWorkloads(List.of(7L)));
        } finally {
            server.stop(0);
        }
    }
}
