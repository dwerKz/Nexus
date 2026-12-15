package ro.tuc.ds2026.messaging;

import java.io.IOException;
import java.util.concurrent.TimeoutException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;

import jakarta.annotation.PreDestroy;

@Component
public class SyncPublisher {
    private static final Logger LOGGER = LoggerFactory.getLogger(SyncPublisher.class);
    private static final AMQP.BasicProperties PROPERTIES = new AMQP.BasicProperties.Builder()
            .contentType("application/json")
            .deliveryMode(2)
            .build();

    private final BrokerSettings settings;
    private Connection connection;
    private Channel channel;

    public SyncPublisher(@Qualifier("syncBroker") BrokerSettings settings) {
        this.settings = settings;
    }

    public void publishAfterCommit(String routingKey, SyncEvent event) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    publish(routingKey, event);
                }
            });
        } else {
            publish(routingKey, event);
        }
    }

    public synchronized void publish(String routingKey, SyncEvent event) {
        try {
            byte[] body = Json.toBytes(event);
            for (int attempt = 1; attempt <= 3; attempt++) {
                try {
                    ensureChannel();
                    channel.basicPublish(SyncTopology.EXCHANGE, routingKey, PROPERTIES, body);
                    LOGGER.info("Published {} for {}", routingKey, event.getEntityId());
                    return;
                } catch (IOException | TimeoutException | RuntimeException ex) {
                    LOGGER.warn("Publish attempt {} of {} failed: {}", attempt, routingKey, ex.getMessage());
                    close();
                    sleep(500);
                }
            }
            LOGGER.error("Could not publish {} for {}", routingKey, event.getEntityId());
        } catch (RuntimeException ex) {
            LOGGER.error("Could not publish {} for {}", routingKey, event.getEntityId(), ex);
        }
    }

    private void ensureChannel() throws IOException, TimeoutException {
        if (connection == null || !connection.isOpen() || channel == null || !channel.isOpen()) {
            close();
            connection = settings.connect("sync-publisher");
            channel = connection.createChannel();
            SyncTopology.declare(channel);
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
