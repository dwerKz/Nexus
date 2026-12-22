package ro.tuc.ds2026.services;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.javamail.JavaMailSender;

import com.sun.net.httpserver.HttpServer;

import ro.tuc.ds2026.entities.Alert;
import ro.tuc.ds2026.entities.Incident;
import ro.tuc.ds2026.messaging.NexusNotification;

class ExternalNotifierTest {
    private final BlockingQueue<String> bodies = new LinkedBlockingQueue<>();
    private final UUID hostId = UUID.randomUUID();
    private HttpServer server;
    private ExternalNotifier notifier;

    @SuppressWarnings("unchecked")
    @BeforeEach
    void setUp() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/hook", exchange -> {
            bodies.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
        });
        server.start();
        String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/hook";
        notifier = new ExternalNotifier(mock(ObjectProvider.class), url, "", "", "HIGH");
    }

    @AfterEach
    void tearDown() {
        notifier.stop();
        server.stop(0);
    }

    private Alert alert(String severity) {
        Alert alert = new Alert();
        alert.setSeverity(severity);
        alert.setTitle("Infrastructure threshold exceeded");
        alert.setDescription("CPU 97%");
        return alert;
    }

    @Test
    void aHighAlertIsSentToTheWebhook() throws Exception {
        notifier.onNotification(new NexusNotification("PERFORMANCE_ALERT", hostId, alert("HIGH")));

        String body = bodies.poll(5, TimeUnit.SECONDS);

        assertNotNull(body);
        assertTrue(body.contains("Infrastructure threshold exceeded"));
        assertTrue(body.contains("\"text\""));
        assertTrue(body.contains(hostId.toString()));
    }

    @Test
    void anAlertBelowTheMinimumSeverityIsNotSent() throws Exception {
        notifier.onNotification(new NexusNotification("PERFORMANCE_ALERT", hostId, alert("MEDIUM")));

        assertNull(bodies.poll(700, TimeUnit.MILLISECONDS));
    }

    @Test
    void aNewIncidentIsSent() throws Exception {
        Incident incident = new Incident();
        incident.setSeverity("CRITICAL");
        incident.setTitle("Possible account compromise");
        incident.setDescription("login after failures");

        notifier.onNotification(new NexusNotification("INCIDENT_CREATED", hostId, incident));

        String body = bodies.poll(5, TimeUnit.SECONDS);
        assertNotNull(body);
        assertTrue(body.contains("Possible account compromise"));
    }

    @Test
    void otherNotificationsAreNotSent() throws Exception {
        notifier.onNotification(new NexusNotification("METRIC_UPDATE", hostId, alert("CRITICAL")));
        notifier.onNotification(new NexusNotification("INCIDENT_UPDATED", hostId, new Incident()));

        assertNull(bodies.poll(700, TimeUnit.MILLISECONDS));
    }

    @SuppressWarnings("unchecked")
    @Test
    void nothingHappensWithoutADestination() throws Exception {
        ExternalNotifier silent = new ExternalNotifier(mock(ObjectProvider.class), "", "", "", "HIGH");

        silent.onNotification(new NexusNotification("PERFORMANCE_ALERT", hostId, alert("CRITICAL")));

        assertNull(bodies.poll(300, TimeUnit.MILLISECONDS));
        silent.stop();
    }
}
