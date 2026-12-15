package ro.tuc.ds2026.messaging;

import java.io.IOException;

import com.rabbitmq.client.Channel;

public final class NotificationTopology {
    public static final String EXCHANGE = "notifications.exchange";

    private NotificationTopology() { }

    public static void declare(Channel channel) throws IOException {
        channel.exchangeDeclare(EXCHANGE, "fanout", true);
    }
}
