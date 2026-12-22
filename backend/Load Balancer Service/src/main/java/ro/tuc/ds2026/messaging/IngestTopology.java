package ro.tuc.ds2026.messaging;

import java.io.IOException;

import com.rabbitmq.client.Channel;

public final class IngestTopology {
    public static final String PREFIX = "ingest.";
    public static final String DEAD_LETTER_QUEUE = "ingest.dead";

    private IngestTopology() { }

    public static String queueFor(int replica) {
        return PREFIX + replica;
    }

    public static void declare(Channel channel, String queue) throws IOException {
        channel.queueDeclare(DEAD_LETTER_QUEUE, true, false, false, null);
        channel.queueDeclare(queue, true, false, false, null);
    }
}
