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
public class ChatEventPublisher {
    private static final Logger LOGGER = LoggerFactory.getLogger(ChatEventPublisher.class);
    private static final AMQP.BasicProperties PROPERTIES = new AMQP.BasicProperties.Builder()
            .contentType("application/json")
            .deliveryMode(1)
            .build();

    private final BrokerSettings settings;
    private Connection connection;
    private Channel channel;

    public ChatEventPublisher(@Qualifier("syncBroker") BrokerSettings settings) {
        this.settings = settings;
    }

    public synchronized void publish(ChatEvent event) {
        byte[] body = Json.toBytes(event);
        for (int attempt = 1; attempt <= 3; attempt++) {
            try {
                ensureChannel();
                channel.basicPublish(ChatTopology.EVENTS_EXCHANGE, "", PROPERTIES, body);
                return;
            } catch (IOException | TimeoutException | RuntimeException ex) {
                LOGGER.warn("Publish attempt {} of chat event {} failed: {}", attempt, event.messageId(), ex.getMessage());
                close();
                sleep(500);
            }
        }
        throw new IllegalStateException("Could not publish chat event " + event.messageId());
    }

    private void ensureChannel() throws IOException, TimeoutException {
        if (connection == null || !connection.isOpen() || channel == null || !channel.isOpen()) {
            close();
            connection = settings.connect("chat-event-publisher");
            channel = connection.createChannel();
            ChatTopology.declareEvents(channel);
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
