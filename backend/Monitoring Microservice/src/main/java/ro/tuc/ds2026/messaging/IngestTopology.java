package ro.tuc.ds2026.messaging;

import java.io.IOException;

import com.rabbitmq.client.Channel;

public final class IngestTopology {

    private IngestTopology() { }

    public static void declare(Channel channel, String queue) throws IOException {
        channel.queueDeclare(queue, true, false, false, null);
    }
}
