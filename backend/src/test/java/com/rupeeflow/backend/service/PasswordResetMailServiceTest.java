package com.rupeeflow.backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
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
    private static final String RECIPIENT = "recipient@example.test";
    private static final ObjectMapper JSON = new ObjectMapper();

    @Test void successSendsExpectedPayloadAndResetUrl() throws Exception {
        AtomicReference<String> body = new AtomicReference<>();
        AtomicReference<String> authorization = new AtomicReference<>();
        HttpServer server = server(200, "{}", exchange -> {
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            try { body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)); } catch (java.io.IOException ex) { throw new RuntimeException(ex); }
        });
        try {
            server.start();
            assertDoesNotThrow(() -> service(server, KEY).send(RECIPIENT, TOKEN, 30));
            assertEquals("Bearer " + KEY, authorization.get());
            JsonNode payload = JSON.readTree(body.get());
            assertEquals("onboarding@resend.dev", payload.path("from").asText());
            assertEquals(RECIPIENT, payload.path("to").asText());
            assertEquals("RupeeFlow password reset", payload.path("subject").asText());
            String content = payload.path("text").asText();
            assertTrue(content.contains("https://rupeeflow.example/reset-password?token=" + TOKEN));
            assertEquals(1, content.split(TOKEN, -1).length - 1);
        } finally { server.stop(0); }
    }

    @Test void nonSuccessResponseThrowsSafeException() throws Exception {
        String providerBody = "provider-private-response";
        HttpServer server = server(401, providerBody, exchange -> { try { exchange.getRequestBody().readAllBytes(); } catch (java.io.IOException ex) { throw new RuntimeException(ex); } });
        try {
            server.start();
            var error = assertThrows(PasswordResetMailService.PasswordResetDeliveryException.class,
                    () -> service(server, KEY).send(RECIPIENT, TOKEN, 30));
            String exposed = error.toString();
            for (String secret : new String[]{KEY, TOKEN, RECIPIENT, providerBody}) assertFalse(exposed.contains(secret));
            assertNull(error.getCause());
        } finally { server.stop(0); }
    }

    @Test void missingConfigurationFailsSafely() {
        var service = new PasswordResetMailService(true, "", "https://example.test", "", "http://127.0.0.1:1/emails", JSON, HttpClient.newHttpClient());
        var error = assertThrows(PasswordResetMailService.PasswordResetDeliveryException.class,
                () -> service.send(RECIPIENT, TOKEN, 30));
        assertFalse(error.toString().contains(TOKEN));
        assertNull(error.getCause());
    }

    @Test void productionEndpointIsDefault() throws Exception {
        try (var input = getClass().getResourceAsStream("/application.properties")) {
            String properties = new String(input.readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(properties.contains("rupeeflow.mail.resend-api-url=${RESEND_API_URL:https://api.resend.com/emails}"));
        }
    }

    @Test void networkFailureIsReportedSafely() {
        var client = HttpClient.newBuilder().connectTimeout(Duration.ofMillis(100)).build();
        var service = new PasswordResetMailService(true, "sender@example.test", "https://rupeeflow.example", KEY,
                "http://127.0.0.1:1/emails", JSON, client);
        var error = assertThrows(PasswordResetMailService.PasswordResetDeliveryException.class,
                () -> service.send(RECIPIENT, TOKEN, 30));
        for (String secret : new String[]{KEY, TOKEN, RECIPIENT}) assertFalse(error.toString().contains(secret));
    }

    private static PasswordResetMailService service(HttpServer server, String key) {
        return new PasswordResetMailService(true, "onboarding@resend.dev", "https://rupeeflow.example/", key,
                "http://127.0.0.1:" + server.getAddress().getPort() + "/emails", JSON, HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(1)).build());
    }

    private static HttpServer server(int status, String response, java.util.function.Consumer<com.sun.net.httpserver.HttpExchange> request) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/emails", exchange -> {
            try { request.accept(exchange); }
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



