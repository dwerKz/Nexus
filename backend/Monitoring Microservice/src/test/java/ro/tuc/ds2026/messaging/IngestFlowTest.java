package ro.tuc.ds2026.messaging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import jakarta.validation.Validator;
import ro.tuc.ds2026.dtos.HostRegistrationRequest;
import ro.tuc.ds2026.entities.Alert;
import ro.tuc.ds2026.entities.Incident;
import ro.tuc.ds2026.entities.MonitoredHost;
import ro.tuc.ds2026.repositories.AlertRepository;
import ro.tuc.ds2026.repositories.IncidentRepository;
import ro.tuc.ds2026.repositories.MonitoredHostRepository;
import ro.tuc.ds2026.services.NexusService;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:nexus;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "ingest.enabled=false",
        "sync.broker.password=test",
        "data.broker.password=test",
        "monitoring.offline-check-ms=3600000"
})
class IngestFlowTest {
    @Autowired
    NexusService nexus;
    @Autowired
    Validator validator;
    @Autowired
    AlertRepository alerts;
    @Autowired
    IncidentRepository incidents;
    @Autowired
    MonitoredHostRepository hosts;
    @MockitoBean
    NotificationPublisher publisher;

    private MeasurementConsumer consumer;
    private UUID hostId;

    @BeforeEach
    void setUp() {
        consumer = new MeasurementConsumer(new BrokerSettings("localhost", 5672, "guest", "guest", "/"),
                nexus, validator, "ingest.test");
        MonitoredHost host = nexus.registerHost(
                new HostRegistrationRequest("web-" + UUID.randomUUID(), "web", "10.0.0.1", "production", true));
        hostId = host.getId();
    }

    private void send(String json) {
        consumer.handle(json.getBytes(StandardCharsets.UTF_8));
    }

    private String metric(UUID eventId, String payload) {
        return "{\"event_id\":\"" + eventId + "\",\"host_id\":\"" + hostId + "\","
                + "\"event_type\":\"INFRASTRUCTURE_METRIC\",\"timestamp\":\"" + Instant.now() + "\","
                + "\"payload\":" + payload + "}";
    }

    private String failedLogin(String type, String sourceIp) {
        return "{\"event_id\":\"" + UUID.randomUUID() + "\",\"host_id\":\"" + hostId + "\","
                + "\"event_type\":\"" + type + "\",\"timestamp\":\"" + Instant.now() + "\","
                + "\"payload\":{\"username\":\"root\",\"sourceIp\":\"" + sourceIp + "\",\"outcome\":\"FAILURE\"}}";
    }

    private List<Alert> hostAlerts() {
        return alerts.findAll().stream().filter(alert -> hostId.equals(alert.getHostId())).toList();
    }

    @Test
    void aHighCpuMetricMarksTheHostOnlineAndRaisesOneAlert() {
        UUID eventId = UUID.randomUUID();
        String payload = "{\"cpuPercent\":99,\"ramPercent\":40,\"diskPercent\":40}";

        send(metric(eventId, payload));
        send(metric(eventId, payload));

        assertEquals("ONLINE", hosts.findById(hostId).orElseThrow().getStatus());
        assertEquals(1, hostAlerts().size());
        assertEquals("PERFORMANCE", hostAlerts().get(0).getCategory());
    }

    @Test
    void aMetricWithoutRequiredValuesIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> send(metric(UUID.randomUUID(), "{\"ramPercent\":40}")));
    }

    @Test
    void aMetricWithAnInvalidTimestampIsRejected() {
        String json = "{\"event_id\":\"" + UUID.randomUUID() + "\",\"host_id\":\"" + hostId + "\","
                + "\"event_type\":\"INFRASTRUCTURE_METRIC\",\"timestamp\":\"yesterday\","
                + "\"payload\":{\"cpuPercent\":10,\"ramPercent\":10,\"diskPercent\":10}}";
        assertThrows(IllegalArgumentException.class, () -> send(json));
    }

    @Test
    void aMessageForAnUnknownHostIsRejected() {
        String json = "{\"event_id\":\"" + UUID.randomUUID() + "\",\"host_id\":\"" + UUID.randomUUID() + "\","
                + "\"event_type\":\"INFRASTRUCTURE_METRIC\",\"timestamp\":\"" + Instant.now() + "\","
                + "\"payload\":{\"cpuPercent\":10,\"ramPercent\":10,\"diskPercent\":10}}";
        assertThrows(IllegalArgumentException.class, () -> send(json));
    }

    @Test
    void repeatedFailedLoginsOpenOneIncidentAndLaterFailuresAreAttachedToIt() {
        for (int i = 0; i < 5; i++) {
            send(failedLogin("failed_login", "203.0.113." + i));
        }

        List<Incident> opened = incidents.findByAffectedHost(hostId);
        assertEquals(1, opened.size());
        assertEquals("Distributed authentication failures", opened.get(0).getTitle());
        assertEquals(1, opened.get(0).getRelatedEvents().size());

        send(failedLogin("FAILED_LOGIN", "203.0.113.9"));

        List<Incident> afterwards = incidents.findByAffectedHost(hostId);
        assertEquals(1, afterwards.size());
        assertEquals(2, afterwards.get(0).getRelatedEvents().size());
        assertTrue(hostAlerts().stream().anyMatch(alert -> "SECURITY".equals(alert.getCategory())));
    }

    @Test
    void anUnsupportedEventTypeIsRejected() {
        String json = "{\"event_id\":\"" + UUID.randomUUID() + "\",\"host_id\":\"" + hostId + "\","
                + "\"event_type\":\"SOMETHING_ELSE\",\"timestamp\":\"" + Instant.now() + "\",\"payload\":{}}";
        assertThrows(IllegalArgumentException.class, () -> send(json));
    }
}
