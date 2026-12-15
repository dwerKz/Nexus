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
        connection = factory.newConnection("device-data-simulator");
        channel = connection.createChannel();
        channel.queueDeclare(config.queue, true, false, false, null);
        channel.confirmSelect();
    }

    public synchronized void publish(Instant timestamp, String deviceId, double kwh) throws IOException {
        byte[] body = toJson(timestamp, deviceId, kwh).getBytes(StandardCharsets.UTF_8);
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

    public static String toJson(Instant timestamp, String deviceId, double kwh) {
        return String.format(Locale.ROOT,
                "{\"timestamp\":\"%s\",\"device_id\":\"%s\",\"measurement_value\":%.4f}", timestamp, deviceId, kwh);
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
