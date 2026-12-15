package ro.tuc.ds2026.messaging;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import jakarta.annotation.PreDestroy;
import ro.tuc.ds2026.services.DeviceSyncService;

@Component
public class DeviceSyncConsumer {
    private final DeviceSyncService service;
    private final QueueListener listener;

    public DeviceSyncConsumer(@Qualifier("syncBroker") BrokerSettings settings, DeviceSyncService service) {
        this.service = service;
        this.listener = new QueueListener(settings, "monitoring-sync", SyncTopology.MONITORING_SERVICE_QUEUE,
                SyncTopology::declare, this::handle);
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
        service.apply(Json.read(body, SyncEvent.class));
    }
}
