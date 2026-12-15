package ro.tuc.ds2026.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;

public class FanoutListener {
    private static final Logger LOGGER = LoggerFactory.getLogger(FanoutListener.class);

    @FunctionalInterface
    public interface Handler {
        void handle(byte[] body) throws Exception;
    }

    private final BrokerSettings settings;
    private final String name;
    private final String exchange;
    private final Handler handler;
    private volatile boolean running;
    private volatile Connection connection;

    public FanoutListener(BrokerSettings settings, String name, String exchange, Handler handler) {
        this.settings = settings;
        this.name = name;
        this.exchange = exchange;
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
                channel.exchangeDeclare(exchange, "fanout", true);
                String queue = channel.queueDeclare().getQueue();
                channel.queueBind(queue, exchange, "");
                channel.basicConsume(queue, true,
                        (consumerTag, delivery) -> deliver(delivery.getBody()),
                        consumerTag -> LOGGER.warn("Consumer of exchange {} was cancelled", exchange));
                LOGGER.info("{} is listening on exchange {}", name, exchange);
                return;
            } catch (Exception ex) {
                LOGGER.warn("{} could not connect to the broker ({}). Retrying in 5 seconds.", name, ex.getMessage());
                sleep(5000);
            }
        }
    }

    private void deliver(byte[] body) {
        try {
            handler.handle(body);
        } catch (Exception ex) {
            LOGGER.warn("{} dropped a message: {}", name, ex.getMessage());
        }
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
