package ro.tuc.ds2026.messaging;

import java.io.IOException;

import com.rabbitmq.client.Channel;

public final class SyncTopology {
    public static final String EXCHANGE = "sync.exchange";

    public static final String USER_CREATED = "user.created";
    public static final String USER_DELETED = "user.deleted";

    private SyncTopology() { }

    public static void declare(Channel channel) throws IOException {
        channel.exchangeDeclare(EXCHANGE, "topic", true);

    }
}
