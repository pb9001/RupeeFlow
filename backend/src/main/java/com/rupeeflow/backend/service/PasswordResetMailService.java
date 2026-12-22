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

    @Autowired
    public PasswordResetMailService(@Value("${rupeeflow.mail.enabled:false}") boolean enabled,
                                    @Value("${rupeeflow.mail.from:}") String from,
                                    @Value("${rupeeflow.mail.frontend-base-url:http://localhost:5173}") String baseUrl,
                                    @Value("${rupeeflow.mail.resend-api-key:}") String apiKey,
                                    @Value("${rupeeflow.mail.resend-api-url:https://api.resend.com/emails}") String apiUrl) {
        this(enabled, from, baseUrl, apiKey, apiUrl, new ObjectMapper(),
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build());
    }

    PasswordResetMailService(boolean enabled, String from, String baseUrl, String apiKey, String apiUrl,
                             ObjectMapper json, HttpClient client) {
        this.enabled = enabled;
        this.from = from;
        this.baseUrl = baseUrl;
        this.apiKey = apiKey;
        this.apiUri = URI.create(apiUrl);
        this.json = json;
        this.client = client;
    }

    public void send(String recipient, String rawToken, int expirationMinutes) {
        if (!enabled) return;
        if (apiKey.isBlank() || from.isBlank()) {
            log.warn("Password reset delivery failed: provider=resend category=configuration");
            throw new PasswordResetDeliveryException();
        }
        String link = baseUrl.replaceAll("/$", "") + "/reset-password?token=" + rawToken;
        String content = "RupeeFlow\n\nA password reset was requested for your account.\n\nReset your password here:\n"
                + link + "\n\nThis link expires in " + expirationMinutes
                + " minutes and can be used only once. If you did not request this, ignore this email.";
        try {
            byte[] body = json.writeValueAsBytes(Map.of("from", from, "to", recipient,
                    "subject", "RupeeFlow password reset", "text", content));
            HttpRequest request = HttpRequest.newBuilder(apiUri)
                    .timeout(Duration.ofSeconds(8))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(body)).build();
            HttpResponse<Void> response = client.send(request, HttpResponse.BodyHandlers.discarding());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                log.warn("Password reset delivery failed: provider=resend status={}", response.statusCode());
                throw new PasswordResetDeliveryException();
            }
        } catch (PasswordResetDeliveryException ex) {
            throw ex;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            log.warn("Password reset delivery failed: provider=resend category=interrupted");
            throw new PasswordResetDeliveryException();
        } catch (Exception ex) {
            log.warn("Password reset delivery failed: provider=resend category=transport");
            throw new PasswordResetDeliveryException();
        }
    }

    public static class PasswordResetDeliveryException extends RuntimeException {
        public PasswordResetDeliveryException() { super("Password recovery delivery failed"); }
    }
}
