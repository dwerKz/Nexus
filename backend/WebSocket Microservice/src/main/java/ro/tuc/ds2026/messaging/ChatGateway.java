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
public class ChatGateway {
    private static final Logger LOGGER = LoggerFactory.getLogger(ChatGateway.class);
    private static final AMQP.BasicProperties PROPERTIES = new AMQP.BasicProperties.Builder()
            .contentType("application/json")
            .deliveryMode(2)
            .build();

    private final BrokerSettings settings;
    private Connection connection;
    private Channel channel;

    public ChatGateway(@Qualifier("syncBroker") BrokerSettings settings) {
        this.settings = settings;
    }

    public synchronized boolean publish(ChatInbound message) {
        byte[] body = Json.toBytes(message);
        for (int attempt = 1; attempt <= 3; attempt++) {
            try {
                ensureChannel();
                channel.basicPublish("", ChatTopology.INBOUND_QUEUE, PROPERTIES, body);
                channel.waitForConfirmsOrDie(5000);
                return true;
            } catch (IOException | TimeoutException | RuntimeException ex) {
                LOGGER.warn("Publish attempt {} of the chat message failed: {}", attempt, ex.getMessage());
                close();
                sleep(500);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                close();
                return false;
            }
        }
        LOGGER.error("Could not publish chat message {}", message.messageId());
        return false;
    }

    private void ensureChannel() throws IOException, TimeoutException {
        if (connection == null || !connection.isOpen() || channel == null || !channel.isOpen()) {
            close();
            connection = settings.connect("chat-gateway");
            channel = connection.createChannel();
            channel.confirmSelect();
            ChatTopology.declareInbound(channel);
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
