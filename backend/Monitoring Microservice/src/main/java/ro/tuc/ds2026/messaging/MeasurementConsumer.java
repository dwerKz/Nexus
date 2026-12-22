package ro.tuc.ds2026.messaging;

import java.time.DateTimeException;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import jakarta.annotation.PreDestroy;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import ro.tuc.ds2026.controllers.handlers.exceptions.model.ResourceConflictException;
import ro.tuc.ds2026.controllers.handlers.exceptions.model.ResourceNotFoundException;
import ro.tuc.ds2026.dtos.InfrastructureMetricRequest;
import ro.tuc.ds2026.dtos.SecurityEventRequest;
import ro.tuc.ds2026.services.NexusService;

@Component
@ConditionalOnProperty(name = "ingest.enabled", havingValue = "true", matchIfMissing = true)
public class MeasurementConsumer {
    private static final Logger LOGGER = LoggerFactory.getLogger(MeasurementConsumer.class);

    private final NexusService nexus;
    private final Validator validator;
    private final QueueListener listener;

    public MeasurementConsumer(@Qualifier("dataBroker") BrokerSettings settings, NexusService nexus,
                               Validator validator, @Value("${ingest.queue:ingest.1}") String queue) {
        this.nexus = nexus;
        this.validator = validator;
        this.listener = new QueueListener(settings, "monitoring-ingest", queue,
                channel -> IngestTopology.declare(channel, queue), this::handle);
    }

    @EventListener(ApplicationReadyEvent.class)
    public void start() {
        listener.start();
    }

    @PreDestroy
    public void stop() {
        listener.stop();
    }

    void handle(byte[] body) {
        DataMessage message = Json.read(body, DataMessage.class);
        if (message.getHostId() == null || message.getEventType() == null) {
            throw new IllegalArgumentException("host_id and event_type are required");
        }
        try {
            dispatch(message);
        } catch (ResourceConflictException | DataIntegrityViolationException ex) {
            LOGGER.info("Ignoring event {}: {}", message.getEventId(), ex.getMessage());
        } catch (ResourceNotFoundException ex) {
            throw new IllegalArgumentException(ex.getMessage(), ex);
        }
    }

    private void dispatch(DataMessage message) {
        String type = message.getEventType().trim().toUpperCase(Locale.ROOT);
        Map<String, Object> payload = message.getPayload() == null ? Map.of() : message.getPayload();
        UUID eventId = message.getEventId() == null ? UUID.randomUUID() : UUID.fromString(message.getEventId());
        UUID hostId = UUID.fromString(message.getHostId());
        Instant timestamp = timestamp(message.getTimestamp());

        if ("INFRASTRUCTURE_METRIC".equals(type)) {
            nexus.ingestMetric(validated(new InfrastructureMetricRequest(
                    eventId, hostId, "INFRASTRUCTURE_METRIC", timestamp,
                    number(payload, "cpuPercent"), number(payload, "ramPercent"), number(payload, "diskPercent"),
                    number(payload, "networkRxMbps"), number(payload, "networkTxMbps"),
                    number(payload, "apiResponseMs"),
                    !payload.containsKey("serverAvailable") || Boolean.TRUE.equals(payload.get("serverAvailable")),
                    !payload.containsKey("applicationAvailable")
                            || Boolean.TRUE.equals(payload.get("applicationAvailable")),
                    Boolean.TRUE.equals(payload.get("simulated")), "rabbitmq:" + type, payload)));
            return;
        }
        if (isSecurityEvent(type)) {
            nexus.ingestSecurityEvent(validated(new SecurityEventRequest(
                    eventId, hostId, type, timestamp,
                    text(payload, "username"), text(payload, "sourceIp"), text(payload, "outcome"),
                    text(payload, "details"), Boolean.TRUE.equals(payload.get("simulated")), "rabbitmq:" + type)));
            return;
        }
        throw new IllegalArgumentException("Unsupported event type: " + type);
    }

    private <T> T validated(T request) {
        Set<ConstraintViolation<T>> violations = validator.validate(request);
        if (!violations.isEmpty()) {
            ConstraintViolation<T> first = violations.iterator().next();
            throw new IllegalArgumentException("Invalid message: " + first.getPropertyPath() + " " + first.getMessage());
        }
        return request;
    }

    private static Instant timestamp(String value) {
        if (value == null) {
            return Instant.now();
        }
        try {
            return Instant.parse(value);
        } catch (DateTimeException ex) {
            throw new IllegalArgumentException("Invalid timestamp: " + value, ex);
        }
    }

    private static Double number(Map<String, Object> payload, String key) {
        Object value = payload.get(key);
        return value instanceof Number n ? n.doubleValue() : null;
    }

    private static String text(Map<String, Object> payload, String key) {
        Object value = payload.get(key);
        return value == null ? null : value.toString();
    }

    private static boolean isSecurityEvent(String eventType) {
        return eventType.startsWith("SECURITY") || eventType.endsWith("_LOGIN")
                || "FAILED_LOGIN".equals(eventType) || "AUTH_FAILURE".equals(eventType)
                || "LOGIN_SUCCESS".equals(eventType) || "AUTH_SUCCESS".equals(eventType)
                || "UNAUTHORIZED_ACCESS".equals(eventType) || "CONFIG_CHANGE".equals(eventType);
    }
}
