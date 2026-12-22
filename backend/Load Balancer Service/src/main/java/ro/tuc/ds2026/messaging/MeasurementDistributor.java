package ro.tuc.ds2026.messaging;

import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicLongArray;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.Delivery;

import jakarta.annotation.PreDestroy;
import ro.tuc.ds2026.balancing.ReplicaSelector;

@Component
public class MeasurementDistributor {
    private static final Logger LOGGER = LoggerFactory.getLogger(MeasurementDistributor.class);
    private static final AMQP.BasicProperties PROPERTIES = new AMQP.BasicProperties.Builder()
            .contentType("application/json")
            .deliveryMode(2)
            .build();

    public record Stats(String sourceQueue, int replicas, long[] forwarded, long total, long rejected) { }

    private final BrokerSettings settings;
    private final ReplicaSelector selector;
    private final String sourceQueue;
    private final AtomicLongArray forwarded;
    private final AtomicLong total = new AtomicLong();
    private final AtomicLong rejected = new AtomicLong();
    private volatile boolean running;
    private volatile Connection connection;
    private volatile Channel consumeChannel;
    private volatile Channel publishChannel;

    public MeasurementDistributor(@Qualifier("dataBroker") BrokerSettings settings, ReplicaSelector selector,
                                  @Value("${lb.source-queue:nexus.events}") String sourceQueue) {
        this.settings = settings;
        this.selector = selector;
        this.sourceQueue = sourceQueue;
        this.forwarded = new AtomicLongArray(selector.replicas());
    }

    @EventListener(ApplicationReadyEvent.class)
    public void start() {
        running = true;
        Thread thread = new Thread(this::connectWithRetry, "load-balancer-connector");
        thread.setDaemon(true);
        thread.start();
    }

    @PreDestroy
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

    public Stats stats() {
        long[] counts = new long[forwarded.length()];
        for (int i = 0; i < counts.length; i++) {
            counts[i] = forwarded.get(i);
        }
        return new Stats(sourceQueue, selector.replicas(), counts, total.get(), rejected.get());
    }

    private void connectWithRetry() {
        while (running) {
            try {
                connection = settings.connect("load-balancer");
                publishChannel = connection.createChannel();
                publishChannel.confirmSelect();
                declare(publishChannel);
                consumeChannel = connection.createChannel();
                consumeChannel.basicQos(50);
                consumeChannel.basicConsume(sourceQueue, false, this::onDelivery,
                        consumerTag -> LOGGER.warn("Consumer of queue {} was cancelled", sourceQueue));
                LOGGER.info("Distributing queue {} over {} replicas", sourceQueue, selector.replicas());
                return;
            } catch (Exception ex) {
                LOGGER.warn("Load balancer could not connect to the broker ({}). Retrying in 5 seconds.", ex.getMessage());
                sleep(5000);
            }
        }
    }

    private void declare(Channel channel) throws IOException {
        channel.queueDeclare(sourceQueue, true, false, false, null);
        for (int replica = 1; replica <= selector.replicas(); replica++) {
            IngestTopology.declare(channel, IngestTopology.queueFor(replica));
        }
    }

    private void onDelivery(String consumerTag, Delivery delivery) throws IOException {
        long tag = delivery.getEnvelope().getDeliveryTag();
        try {
            int replica = selector.select(hostOf(delivery.getBody()));
            publishChannel.basicPublish("", IngestTopology.queueFor(replica), PROPERTIES, delivery.getBody());
            publishChannel.waitForConfirmsOrDie(5000);
            consumeChannel.basicAck(tag, false);
            forwarded.incrementAndGet(replica - 1);
            long count = total.incrementAndGet();
            if (count % 100 == 0) {
                LOGGER.info("Forwarded {} readings, per replica: {}", count, perReplica());
            }
        } catch (IllegalArgumentException ex) {
            rejected.incrementAndGet();
            LOGGER.warn("Moving invalid message to the dead-letter queue: {}", ex.getMessage());
            deadLetter(delivery, tag);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            consumeChannel.basicNack(tag, false, true);
        } catch (Exception ex) {
            LOGGER.error("Could not forward the message, it will be redelivered", ex);
            sleep(1000);
            consumeChannel.basicNack(tag, false, true);
        }
    }

    private void deadLetter(Delivery delivery, long tag) throws IOException {
        try {
            publishChannel.basicPublish("", IngestTopology.DEAD_LETTER_QUEUE, PROPERTIES, delivery.getBody());
            publishChannel.waitForConfirmsOrDie(5000);
            consumeChannel.basicAck(tag, false);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            consumeChannel.basicNack(tag, false, true);
        } catch (Exception ex) {
            LOGGER.error("Could not store the message in the dead-letter queue, it will be redelivered", ex);
            consumeChannel.basicNack(tag, false, true);
        }
    }

    private String perReplica() {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < forwarded.length(); i++) {
            if (i > 0) {
                text.append(", ");
            }
            text.append(IngestTopology.queueFor(i + 1)).append('=').append(forwarded.get(i));
        }
        return text.toString();
    }

    static String hostOf(byte[] body) {
        DataMessage message = Json.read(body, DataMessage.class);
        if (message.getHostId() == null) {
            throw new IllegalArgumentException("host_id is required");
        }
        return UUID.fromString(message.getHostId()).toString();
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
