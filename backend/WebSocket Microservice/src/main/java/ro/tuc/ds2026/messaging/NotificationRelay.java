package ro.tuc.ds2026.messaging;


import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

import jakarta.annotation.PreDestroy;

@Component
public class NotificationRelay {
    private final SimpMessagingTemplate template;
    private final FanoutListener listener;

    public NotificationRelay(@Qualifier("syncBroker") BrokerSettings settings, SimpMessagingTemplate template) {
        this.template = template;
        this.listener = new FanoutListener(settings, "ws-notifications", ChatTopology.NOTIFICATIONS_EXCHANGE, this::handle);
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
        NexusNotification notification = Json.read(body, NexusNotification.class);
        if (notification.type() == null) {
            throw new IllegalArgumentException("Unsupported notification payload");
        }
        template.convertAndSend("/topic/nexus", notification);
    }
}
