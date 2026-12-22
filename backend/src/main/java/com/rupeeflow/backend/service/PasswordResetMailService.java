package com.rupeeflow.backend.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

@Service
public class PasswordResetMailService {
    private static final Logger log = LoggerFactory.getLogger(PasswordResetMailService.class);
    private final HttpClient client;
    private final ObjectMapper json;
    private final boolean enabled;
    private final String from;
    private final String baseUrl;
    private final String apiKey;
    private final URI apiUri;
    private final Duration requestTimeout;

    @Autowired
    public PasswordResetMailService(@Value("${rupeeflow.mail.enabled:false}") boolean enabled,
                                    @Value("${rupeeflow.mail.from:}") String from,
                                    @Value("${rupeeflow.mail.frontend-base-url:http://localhost:5173}") String baseUrl,
                                    @Value("${rupeeflow.mail.brevo-api-key:}") String apiKey,
                                    @Value("${rupeeflow.mail.brevo-api-url:https://api.brevo.com/v3/smtp/email}") String apiUrl) {
        this(enabled, from, baseUrl, apiKey, apiUrl, new ObjectMapper(),
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build(), Duration.ofSeconds(8));
    }

    PasswordResetMailService(boolean enabled, String from, String baseUrl, String apiKey, String apiUrl,
                             ObjectMapper json, HttpClient client) {
        this(enabled, from, baseUrl, apiKey, apiUrl, json, client, Duration.ofSeconds(8));
    }

    PasswordResetMailService(boolean enabled, String from, String baseUrl, String apiKey, String apiUrl,
                             ObjectMapper json, HttpClient client, Duration requestTimeout) {
        this.enabled = enabled;
        this.from = from;
        this.baseUrl = baseUrl;
        this.apiKey = apiKey;
        this.apiUri = URI.create(apiUrl);
        this.json = json;
        this.client = client;
        this.requestTimeout = requestTimeout;
    }

    public void send(String recipient, String rawToken, int expirationMinutes) {
        send(recipient, rawToken, expirationMinutes, com.rupeeflow.backend.enums.Role.USER);
    }

    public void send(String recipient, String rawToken, int expirationMinutes, com.rupeeflow.backend.enums.Role role) {
        if (!enabled) return;
        if (apiKey.isBlank() || from.isBlank()) {
            log.warn("Password reset delivery failed: provider=brevo category=configuration");
            throw new PasswordResetDeliveryException();
        }
        String link = baseUrl.replaceAll("/$", "") + "/reset-password?token=" + rawToken + "&role=" + role.name();
        String content = "RupeeFlow\n\nA password reset was requested for your account.\n\nReset your password here:\n"
                + link + "\n\nThis link expires in " + expirationMinutes
                + " minutes and can be used only once. If you did not request this, ignore this email.";
        try {
            byte[] body = json.writeValueAsBytes(Map.of(
                    "sender", Map.of("name", "RupeeFlow", "email", from),
                    "to", new Object[]{Map.of("email", recipient)},
                    "subject", "RupeeFlow password reset", "textContent", content));
            HttpRequest request = HttpRequest.newBuilder(apiUri)
                    .timeout(requestTimeout)
                    .header("api-key", apiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(body)).build();
            HttpResponse<Void> response = client.send(request, HttpResponse.BodyHandlers.discarding());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                log.warn("Password reset delivery failed: provider=brevo status={}", response.statusCode());
                throw new PasswordResetDeliveryException();
            }
        } catch (PasswordResetDeliveryException ex) {
            throw ex;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            log.warn("Password reset delivery failed: provider=brevo category=interrupted");
            throw new PasswordResetDeliveryException();
        } catch (Exception ex) {
            log.warn("Password reset delivery failed: provider=brevo category=transport");
            throw new PasswordResetDeliveryException();
        }
    }

    public static class PasswordResetDeliveryException extends RuntimeException {
        public PasswordResetDeliveryException() { super("Password recovery delivery failed"); }
    }
}
