package ro.tuc.ds2026.simulator;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Locale;
import java.util.concurrent.TimeoutException;

import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;

public class MeasurementPublisher implements AutoCloseable {
    private static final AMQP.BasicProperties PROPERTIES = new AMQP.BasicProperties.Builder()
            .contentType("application/json")
            .deliveryMode(2)
            .build();

    private final SimulatorConfig config;
    private Connection connection;
    private Channel channel;

    public MeasurementPublisher(SimulatorConfig config) {
        this.config = config;
    }

    public void open() throws IOException, TimeoutException {
        ConnectionFactory factory = new ConnectionFactory();
        factory.setHost(config.host);
        factory.setPort(config.port);
        factory.setUsername(config.username);
        factory.setPassword(config.password);
        factory.setVirtualHost(config.virtualHost);
        factory.setConnectionTimeout(5000);
        factory.setAutomaticRecoveryEnabled(true);
        connection = factory.newConnection("host-data-simulator");
        channel = connection.createChannel();
        channel.queueDeclare(config.queue, true, false, false, null);
        channel.confirmSelect();
    }

    public synchronized void publish(Instant timestamp, String hostId, double load) throws IOException {
        byte[] body = toJson(timestamp, hostId, load).getBytes(StandardCharsets.UTF_8);
        channel.basicPublish("", config.queue, PROPERTIES, body);
        try {
            channel.waitForConfirmsOrDie(5000);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted while waiting for the broker confirmation", ex);
        } catch (TimeoutException ex) {
            throw new IOException("The broker did not confirm the message", ex);
        }
    }

    public synchronized void publishSecurity(Instant timestamp, String hostId, String eventType,
                                             String sourceIp, String outcome, String details) throws IOException {
        String json = String.format(Locale.ROOT,
                "{\"event_id\":\"%s\",\"event_type\":\"%s\",\"host_id\":\"%s\",\"timestamp\":\"%s\","
                + "\"payload\":{\"sourceIp\":\"%s\",\"outcome\":\"%s\",\"details\":\"%s\",\"simulated\":true}}",
                java.util.UUID.randomUUID(), eventType, hostId, timestamp, sourceIp, outcome,
                details.replace("\"", "\\\""));
        channel.basicPublish("", config.queue, PROPERTIES, json.getBytes(StandardCharsets.UTF_8));
        try {
            channel.waitForConfirmsOrDie(5000);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted while waiting for the broker confirmation", ex);
        } catch (TimeoutException ex) {
            throw new IOException("The broker did not confirm the message", ex);
        }
    }

    public static String toJson(Instant timestamp, String hostId, double load) {
        return String.format(Locale.ROOT,
                "{\"event_id\":\"%s\",\"event_type\":\"INFRASTRUCTURE_METRIC\",\"host_id\":\"%s\","
                + "\"timestamp\":\"%s\","
                + "\"payload\":{\"cpuPercent\":%.1f,\"ramPercent\":%.1f,\"diskPercent\":%.1f,\"networkRxMbps\":%.1f,\"networkTxMbps\":%.1f,\"apiResponseMs\":%.0f,\"simulated\":true}}",
                java.util.UUID.randomUUID(), hostId, timestamp,
                percent(20.0 + load * 35.0), percent(45.0 + load * 12.0), 42.0,
                40.0 + load * 30.0, 30.0 + load * 20.0, 120.0 + load * 60.0);
    }

    private static double percent(double value) {
        return Math.max(0.0, Math.min(100.0, value));
    }

    @Override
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
}
