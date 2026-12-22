package ro.tuc.ds2026.messaging;

import java.io.IOException;
import java.util.concurrent.TimeoutException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;

import jakarta.annotation.PreDestroy;

@Component
public class NotificationPublisher {
    private static final Logger LOGGER = LoggerFactory.getLogger(NotificationPublisher.class);
    private static final AMQP.BasicProperties PROPERTIES = new AMQP.BasicProperties.Builder()
            .contentType("application/json")
            .deliveryMode(1)
            .build();

    private final BrokerSettings settings;
    private Connection connection;
    private Channel channel;

    public NotificationPublisher(@Qualifier("syncBroker") BrokerSettings settings) {
        this.settings = settings;
    }

    public void publishNexus(NexusNotification notification) {
        publishRaw(Json.toBytes(notification));
    }

    private synchronized void publishRaw(byte[] body) {
        try {
            for (int attempt = 1; attempt <= 3; attempt++) {
                try {
                    ensureChannel();
                    channel.basicPublish(NotificationTopology.EXCHANGE, "", PROPERTIES, body);
                    return;
                } catch (IOException | TimeoutException | RuntimeException ex) {
                    LOGGER.warn("Publish attempt {} of a NEXUS notification failed: {}", attempt, ex.getMessage());
                    close();
                    sleep(500);
                }
            }
            LOGGER.error("Could not publish a NEXUS notification");
        } catch (RuntimeException ex) {
            LOGGER.error("Could not publish a NEXUS notification", ex);
        }
    }

    private void ensureChannel() throws IOException, TimeoutException {
        if (connection == null || !connection.isOpen() || channel == null || !channel.isOpen()) {
            close();
            connection = settings.connect("notification-publisher");
            channel = connection.createChannel();
            NotificationTopology.declare(channel);
        }
    }

    @PreDestroy
    public synchronized void close() {
        try {
            if (connection != null) {
                connection.close();
            }
        } catch (Exception ignored) {
        }
        connection = null;
        channel = null;
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
