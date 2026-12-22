package ro.tuc.ds2026.messaging;

import java.io.IOException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.Delivery;
import com.rabbitmq.client.MessageProperties;

public class QueueListener {
    private static final Logger LOGGER = LoggerFactory.getLogger(QueueListener.class);

    @FunctionalInterface
    public interface Handler {
        void handle(byte[] body) throws Exception;
    }

    @FunctionalInterface
    public interface Topology {
        void declare(Channel channel) throws IOException;
    }

    private final BrokerSettings settings;
    private final String name;
    private final String queue;
    private final Topology topology;
    private final Handler handler;
    private volatile boolean running;
    private volatile Connection connection;

    public QueueListener(BrokerSettings settings, String name, String queue, Topology topology, Handler handler) {
        this.settings = settings;
        this.name = name;
        this.queue = queue;
        this.topology = topology;
        this.handler = handler;
    }

    public void start() {
        running = true;
        Thread thread = new Thread(this::connectWithRetry, name + "-connector");
        thread.setDaemon(true);
        thread.start();
    }

    public void stop() {
        running = false;
        Connection current = connection;
        if (current != null) {
            try {
                current.close();
            } catch (Exception ignored) {
            }
        }
    }

    private void connectWithRetry() {
        while (running) {
            try {
                connection = settings.connect(name);
                Channel channel = connection.createChannel();
                topology.declare(channel);
                channel.basicQos(20);
                channel.basicConsume(queue, false,
                        (consumerTag, delivery) -> onDelivery(channel, delivery),
                        consumerTag -> LOGGER.warn("Consumer of queue {} was cancelled", queue));
                LOGGER.info("{} is listening on queue {}", name, queue);
                return;
            } catch (Exception ex) {
                LOGGER.warn("{} could not connect to the broker ({}). Retrying in 5 seconds.", name, ex.getMessage());
                sleep(5000);
            }
        }
    }

    private void onDelivery(Channel channel, Delivery delivery) throws IOException {
        long tag = delivery.getEnvelope().getDeliveryTag();
        try {
            handler.handle(delivery.getBody());
            channel.basicAck(tag, false);
        } catch (IllegalArgumentException ex) {
            LOGGER.warn("Moving invalid message from {} to the dead-letter queue: {}", queue, ex.getMessage());
            deadLetter(channel, delivery, tag);
        } catch (Exception ex) {
            if (delivery.getEnvelope().isRedeliver()) {
                LOGGER.error("Message from {} failed again, moving it to the dead-letter queue", queue, ex);
                deadLetter(channel, delivery, tag);
                return;
            }
            LOGGER.error("Could not process message from {}, it will be redelivered once", queue, ex);
            sleep(1000);
            channel.basicNack(tag, false, true);
        }
    }

    private void deadLetter(Channel channel, Delivery delivery, long tag) throws IOException {
        channel.basicPublish("", IngestTopology.DEAD_LETTER_QUEUE, MessageProperties.PERSISTENT_BASIC,
                delivery.getBody());
        channel.basicAck(tag, false);
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
