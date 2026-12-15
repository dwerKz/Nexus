package ro.tuc.ds2026.messaging;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import jakarta.annotation.PreDestroy;
import ro.tuc.ds2026.services.MeasurementService;

@Component
public class MeasurementConsumer {
    private final MeasurementService service;
    private final QueueListener listener;

    public MeasurementConsumer(@Qualifier("dataBroker") BrokerSettings settings, MeasurementService service,
                               @Value("${ingest.queue:ingest.1}") String queue) {
        this.service = service;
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
        service.process(Json.read(body, DataMessage.class));
    }
}
