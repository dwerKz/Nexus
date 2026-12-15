package ro.tuc.ds2026.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import jakarta.annotation.PreDestroy;
import ro.tuc.ds2026.entities.UserRef;
import ro.tuc.ds2026.repositories.UserRefRepository;

@Component
public class UserSyncConsumer {
    private static final Logger LOGGER = LoggerFactory.getLogger(UserSyncConsumer.class);

    private final UserRefRepository users;
    private final QueueListener listener;

    public UserSyncConsumer(@Qualifier("syncBroker") BrokerSettings settings, UserRefRepository users) {
        this.users = users;
        this.listener = new QueueListener(settings, "device-service-sync",
                SyncTopology.DEVICE_SERVICE_QUEUE, SyncTopology::declare, this::handle);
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
        SyncEvent event = Json.read(body, SyncEvent.class);
        if (event.getType() == null || event.getEntityId() == null) {
            throw new IllegalArgumentException("Event without type or id");
        }
        switch (event.getType()) {
            case SyncTopology.USER_CREATED -> {
                users.save(new UserRef(event.getEntityId()));
                LOGGER.info("Synchronized user {}", event.getEntityId());
            }
            case SyncTopology.USER_DELETED -> {
                users.deleteById(event.getEntityId());
                LOGGER.info("Removed synchronized user {}", event.getEntityId());
            }
            default -> throw new IllegalArgumentException("Unknown event type: " + event.getType());
        }
    }
}
