package ro.tuc.ds2026.messaging;

import java.io.IOException;

import com.rabbitmq.client.Channel;

public final class ChatTopology {
    public static final String INBOUND_QUEUE = "chat.inbound";
    public static final String EVENTS_EXCHANGE = "chat.events";

    private ChatTopology() { }

    public static void declareInbound(Channel channel) throws IOException {
        channel.queueDeclare(INBOUND_QUEUE, true, false, false, null);
    }

    public static void declareEvents(Channel channel) throws IOException {
        channel.exchangeDeclare(EVENTS_EXCHANGE, "fanout", true);
    }
}
