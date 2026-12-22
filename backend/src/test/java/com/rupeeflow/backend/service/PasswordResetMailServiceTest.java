package com.rupeeflow.backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import com.rupeeflow.backend.enums.Role;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class PasswordResetMailServiceTest {
    private static final String KEY = "test-key-never-real";
    private static final String TOKEN = "raw-reset-token-test";
    private static final String RECIPIENT = "registered-user@example.test";
    private static final ObjectMapper JSON = new ObjectMapper();

    @Test void successUsesBrevoPayloadSenderRecipientAndResetUrl() throws Exception {
        AtomicReference<String> body = new AtomicReference<>();
        AtomicReference<String> apiKey = new AtomicReference<>();
        AtomicReference<String> path = new AtomicReference<>();
        HttpServer server = server(200, "{}", exchange -> {
            apiKey.set(exchange.getRequestHeaders().getFirst("api-key"));
            path.set(exchange.getRequestURI().getPath());
            try { body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)); }
            catch (java.io.IOException ex) { throw new RuntimeException(ex); }
        });
        try {
            server.start();
            assertDoesNotThrow(() -> service(server, KEY, Duration.ofSeconds(1)).send(RECIPIENT, TOKEN, 30));
            assertEquals("/v3/smtp/email", path.get());
            assertEquals(KEY, apiKey.get());
            JsonNode payload = JSON.readTree(body.get());
            assertEquals("RupeeFlow", payload.path("sender").path("name").asText());
            assertEquals("rupeeflow.auth.india@gmail.com", payload.path("sender").path("email").asText());
            assertEquals(RECIPIENT, payload.path("to").get(0).path("email").asText());
            String content = payload.path("textContent").asText();
            assertTrue(content.contains("https://rupeeflow.example/reset-password?token=" + TOKEN));
            assertEquals(1, content.split(TOKEN, -1).length - 1);
        } finally { server.stop(0); }
    }

    @Test void adminResetLinkRetainsAdminWorkspaceRole() throws Exception {
        AtomicReference<String> body = new AtomicReference<>();
        HttpServer server = server(200, "{}", exchange -> {
            try { body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)); }
            catch (java.io.IOException ex) { throw new RuntimeException(ex); }
        });
        try {
            server.start();
            service(server, KEY, Duration.ofSeconds(1)).send(RECIPIENT, TOKEN, 30, Role.ADMIN);
            String content = JSON.readTree(body.get()).path("textContent").asText();
            assertTrue(content.contains("/reset-password?token=" + TOKEN + "&role=ADMIN"));
        } finally { server.stop(0); }
    }

    @Test void clientAndServerFailuresThrowSafeDeliveryException() throws Exception {
        for (int status : new int[]{400, 500}) {
            String providerBody = "provider-private-response";
            HttpServer server = server(status, providerBody, exchange -> {
                try { exchange.getRequestBody().readAllBytes(); } catch (java.io.IOException ex) { throw new RuntimeException(ex); }
            });
            try {
                server.start();
                var error = assertThrows(PasswordResetMailService.PasswordResetDeliveryException.class,
                        () -> service(server, KEY, Duration.ofSeconds(1)).send(RECIPIENT, TOKEN, 30));
                assertNull(error.getCause());
                for (String secret : new String[]{KEY, TOKEN, RECIPIENT, providerBody}) assertFalse(error.toString().contains(secret));
            } finally { server.stop(0); }
        }
    }

    @Test void missingConfigurationFailsSafely() {
        var service = new PasswordResetMailService(true, "", "https://example.test", "", "http://127.0.0.1:1/emails", JSON, HttpClient.newHttpClient());
        var error = assertThrows(PasswordResetMailService.PasswordResetDeliveryException.class,
                () -> service.send(RECIPIENT, TOKEN, 30));
        assertFalse(error.toString().contains(TOKEN));
        assertNull(error.getCause());
    }

    @Test void productionEndpointIsBrevoDefault() throws Exception {
        try (var input = getClass().getResourceAsStream("/application.properties")) {
            String properties = new String(input.readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(properties.contains("rupeeflow.mail.brevo-api-key=${BREVO_API_KEY:}"));
            assertTrue(properties.contains("rupeeflow.mail.brevo-api-url=${BREVO_API_URL:https://api.brevo.com/v3/smtp/email}"));
        }
    }

    @Test void networkFailureIsReportedSafely() {
        var service = new PasswordResetMailService(true, "sender@example.test", "https://rupeeflow.example", KEY,
                "http://127.0.0.1:1/emails", JSON, HttpClient.newBuilder().connectTimeout(Duration.ofMillis(100)).build());
        var error = assertThrows(PasswordResetMailService.PasswordResetDeliveryException.class,
                () -> service.send(RECIPIENT, TOKEN, 30));
        for (String secret : new String[]{KEY, TOKEN, RECIPIENT}) assertFalse(error.toString().contains(secret));
    }

    @Test void requestTimeoutThrowsDeliveryException() throws Exception {
        HttpServer server = server(200, "{}", exchange -> {
            try { exchange.getRequestBody().readAllBytes(); } catch (java.io.IOException ex) { throw new RuntimeException(ex); }
            try { Thread.sleep(300); } catch (InterruptedException ex) { Thread.currentThread().interrupt(); }
        });
        try {
            server.start();
            var service = service(server, KEY, Duration.ofMillis(50));
            assertThrows(PasswordResetMailService.PasswordResetDeliveryException.class,
                    () -> service.send(RECIPIENT, TOKEN, 30));
        } finally { server.stop(0); }
    }

    private static PasswordResetMailService service(HttpServer server, String key, Duration timeout) {
        return new PasswordResetMailService(true, "rupeeflow.auth.india@gmail.com", "https://rupeeflow.example/", key,
                "http://127.0.0.1:" + server.getAddress().getPort() + "/v3/smtp/email", JSON,
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(1)).build(), timeout);
    }

    private static HttpServer server(int status, String response, java.util.function.Consumer<com.sun.net.httpserver.HttpExchange> request) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v3/smtp/email", exchange -> {
            try { request.accept(exchange); } catch (Exception ex) { throw new RuntimeException(ex); }
            finally {
                byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(status, bytes.length);
                exchange.getResponseBody().write(bytes);
                exchange.close();
            }
        });
        return server;
    }
}
