package ro.tuc.ds2026.messaging;

import java.io.IOException;

import com.rabbitmq.client.Channel;

public final class SyncTopology {
    public static final String EXCHANGE = "sync.exchange";
    public static final String DEVICE_SERVICE_QUEUE = "sync.device-service";
    public static final String MONITORING_SERVICE_QUEUE = "sync.monitoring-service";

    public static final String USER_CREATED = "user.created";
    public static final String USER_DELETED = "user.deleted";
    public static final String DEVICE_CREATED = "device.created";
    public static final String DEVICE_UPDATED = "device.updated";
    public static final String DEVICE_DELETED = "device.deleted";

    private SyncTopology() { }

    public static void declare(Channel channel) throws IOException {
        channel.exchangeDeclare(EXCHANGE, "topic", true);

        channel.queueDeclare(DEVICE_SERVICE_QUEUE, true, false, false, null);
        channel.queueBind(DEVICE_SERVICE_QUEUE, EXCHANGE, "user.*");

        channel.queueDeclare(MONITORING_SERVICE_QUEUE, true, false, false, null);
        channel.queueBind(MONITORING_SERVICE_QUEUE, EXCHANGE, "device.*");
    }
}
