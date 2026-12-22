package ro.tuc.ds2026.services;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import jakarta.annotation.PreDestroy;
import ro.tuc.ds2026.entities.Alert;
import ro.tuc.ds2026.entities.Incident;
import ro.tuc.ds2026.messaging.Json;
import ro.tuc.ds2026.messaging.NexusNotification;

@Component
public class ExternalNotifier {
    private static final Logger LOGGER = LoggerFactory.getLogger(ExternalNotifier.class);
    private static final List<String> SEVERITIES = List.of("LOW", "MEDIUM", "HIGH", "CRITICAL");

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final ExecutorService executor = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "external-notifier");
        thread.setDaemon(true);
        return thread;
    });
    private final ObjectProvider<JavaMailSender> mail;
    private final String webhookUrl;
    private final String emailTo;
    private final String emailFrom;
    private final int minimumSeverity;

    public ExternalNotifier(ObjectProvider<JavaMailSender> mail,
                            @Value("${notifications.webhook-url:}") String webhookUrl,
                            @Value("${notifications.email-to:}") String emailTo,
                            @Value("${notifications.email-from:}") String emailFrom,
                            @Value("${notifications.min-severity:HIGH}") String minimumSeverity) {
        this.mail = mail;
        this.webhookUrl = webhookUrl.trim();
        this.emailTo = emailTo.trim();
        this.emailFrom = emailFrom.trim();
        this.minimumSeverity = Math.max(0, SEVERITIES.indexOf(minimumSeverity.trim().toUpperCase(Locale.ROOT)));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onNotification(NexusNotification notification) {
        if (webhookUrl.isEmpty() && emailTo.isEmpty()) {
            return;
        }
        String severity;
        String title;
        String description;
        if (notification.payload() instanceof Alert alert && notification.type().endsWith("_ALERT")) {
            severity = alert.getSeverity();
            title = alert.getTitle();
            description = alert.getDescription();
        } else if (notification.payload() instanceof Incident incident && "INCIDENT_CREATED".equals(notification.type())) {
            severity = incident.getSeverity();
            title = incident.getTitle();
            description = incident.getDescription();
        } else {
            return;
        }
        if (severity == null || SEVERITIES.indexOf(severity.toUpperCase(Locale.ROOT)) < minimumSeverity) {
            return;
        }
        String message = "[" + severity + "] " + title + ": " + description + " (host " + notification.hostId() + ")";
        executor.submit(() -> deliver(title, message));
    }

    private void deliver(String subject, String message) {
        if (!webhookUrl.isEmpty()) {
            sendWebhook(message);
        }
        if (!emailTo.isEmpty()) {
            sendEmail(subject, message);
        }
    }

    private void sendWebhook(String message) {
        try {
            Map<String, String> body = new LinkedHashMap<>();
            body.put("text", message);
            body.put("content", message);
            HttpRequest request = HttpRequest.newBuilder(URI.create(webhookUrl))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(Json.toBytes(body)))
                    .build();
            HttpResponse<Void> response = http.send(request, HttpResponse.BodyHandlers.discarding());
            if (response.statusCode() >= 300) {
                LOGGER.warn("The notification webhook answered with status {}", response.statusCode());
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch (Exception ex) {
            LOGGER.warn("Could not call the notification webhook: {}", ex.getMessage());
        }
    }

    private void sendEmail(String subject, String message) {
        JavaMailSender sender = mail.getIfAvailable();
        if (sender == null) {
            LOGGER.warn("NOTIFY_EMAIL_TO is set but no mail server is configured (SPRING_MAIL_HOST)");
            return;
        }
        try {
            SimpleMailMessage mailMessage = new SimpleMailMessage();
            mailMessage.setTo(emailTo.split("\\s*,\\s*"));
            if (!emailFrom.isEmpty()) {
                mailMessage.setFrom(emailFrom);
            }
            mailMessage.setSubject("NEXUS: " + subject);
            mailMessage.setText(message);
            sender.send(mailMessage);
        } catch (Exception ex) {
            LOGGER.warn("Could not send the notification email: {}", ex.getMessage());
        }
    }

    @PreDestroy
    public void stop() {
        executor.shutdown();
    }
}
