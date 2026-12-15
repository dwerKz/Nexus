package ro.tuc.ds2026.messaging;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import jakarta.annotation.PreDestroy;
import ro.tuc.ds2026.services.SupportService;

@Component
public class InboundConsumer {
    private final SupportService service;
    private final QueueListener listener;

    public InboundConsumer(@Qualifier("syncBroker") BrokerSettings settings, SupportService service) {
        this.service = service;
        this.listener = new QueueListener(settings, "support-inbound", ChatTopology.INBOUND_QUEUE,
                ChatTopology::declareInbound, this::handle);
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
        service.handle(Json.read(body, ChatInbound.class));
    }
}
