package com.rupeeflow.backend.service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;

@Service
public class PasswordResetMailService {
    private final JavaMailSender sender;
    private final boolean enabled;
    private final String from;
    private final String baseUrl;

    public PasswordResetMailService(JavaMailSender sender,
                                    @Value("${rupeeflow.mail.enabled:false}") boolean enabled,
                                    @Value("${rupeeflow.mail.from:}") String from,
                                    @Value("${rupeeflow.mail.frontend-base-url:http://localhost:5173}") String baseUrl) {
        this.sender = sender;
        this.enabled = enabled;
        this.from = from;
        this.baseUrl = baseUrl;
    }

    public void send(String recipient, String rawToken, int expirationMinutes) {
        if (!enabled) return;
        try {
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, StandardCharsets.UTF_8.name());
            helper.setTo(recipient);
            if (!from.isBlank()) helper.setFrom(from);
            helper.setSubject("RupeeFlow password reset");
            String link = baseUrl.replaceAll("/$", "") + "/reset-password?token=" + rawToken;
            helper.setText("RupeeFlow\n\nA password reset was requested for your account.\n\nReset your password here:\n"
                    + link + "\n\nThis link expires in " + expirationMinutes
                    + " minutes and can be used only once. If you did not request this, ignore this email.", false);
            sender.send(message);
        } catch (MessagingException | MailException ex) {
            throw new PasswordResetDeliveryException();
        }
    }

    public static class PasswordResetDeliveryException extends RuntimeException {
        public PasswordResetDeliveryException() { super("Password recovery delivery failed"); }
    }
}
