package ro.tuc.ds2026.services;

import java.io.IOException;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicLong;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.GetResponse;
import com.rabbitmq.client.MessageProperties;
import com.rabbitmq.client.ShutdownSignalException;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import ro.tuc.ds2026.controllers.handlers.exceptions.model.ServiceUnavailableException;
import ro.tuc.ds2026.messaging.BrokerSettings;
import ro.tuc.ds2026.messaging.IngestTopology;

@Service
public class DeadLetterService {
    private static final Logger LOGGER = LoggerFactory.getLogger(DeadLetterService.class);
    private static final int MAX_REPLAY = 1000;

    @FunctionalInterface
    interface Connector {
        Connection open() throws IOException, TimeoutException;
    }

    private final Connector connector;
    private final String sourceQueue;
    private final AtomicLong depth = new AtomicLong();

    @Autowired
    public DeadLetterService(@Qualifier("dataBroker") BrokerSettings settings,
                             @Value("${ingest.source-queue:nexus.events}") String sourceQueue,
                             ObjectProvider<MeterRegistry> registry) {
        this(() -> settings.connect("monitoring-dead-letters"), sourceQueue, registry);
    }

    DeadLetterService(Connector connector, String sourceQueue, ObjectProvider<MeterRegistry> registry) {
        this.connector = connector;
        this.sourceQueue = sourceQueue;
        registry.ifAvailable(meters -> Gauge.builder("nexus.ingest.dead.letters", depth, AtomicLong::get)
                .description("Messages waiting in the ingest dead-letter queue")
                .register(meters));
    }

    @Scheduled(initialDelay = 5000, fixedDelayString = "${monitoring.dead-letter-poll-ms:30000}")
    public void refresh() {
        try {
            count();
        } catch (ServiceUnavailableException ex) {
            LOGGER.debug("Dead-letter depth not refreshed: {}", ex.getMessage());
        }
    }

    public long cached() {
        return depth.get();
    }

    public long count() {
        try (Connection connection = connector.open(); Channel channel = connection.createChannel()) {
            long messages = channel.queueDeclarePassive(IngestTopology.DEAD_LETTER_QUEUE).getMessageCount();
            depth.set(messages);
            return messages;
        } catch (IOException ex) {
            if (isMissingQueue(ex)) {
                depth.set(0);
                return 0;
            }
            throw new ServiceUnavailableException("The message broker is not reachable", ex);
        } catch (TimeoutException ex) {
            throw new ServiceUnavailableException("The message broker is not reachable", ex);
        }
    }

    private static boolean isMissingQueue(IOException ex) {
        return ex.getCause() instanceof ShutdownSignalException signal
                && signal.getReason() instanceof AMQP.Channel.Close close
                && close.getReplyCode() == 404;
    }

    public int replay(int limit) {
        int max = Math.min(Math.max(limit, 1), MAX_REPLAY);
        int replayed = 0;
        try (Connection connection = connector.open(); Channel channel = connection.createChannel()) {
            channel.confirmSelect();
            while (replayed < max) {
                GetResponse message = channel.basicGet(IngestTopology.DEAD_LETTER_QUEUE, false);
                if (message == null) {
                    break;
                }
                channel.basicPublish("", sourceQueue, MessageProperties.PERSISTENT_BASIC, message.getBody());
                channel.waitForConfirmsOrDie(5000);
                channel.basicAck(message.getEnvelope().getDeliveryTag(), false);
                replayed++;
            }
        } catch (IOException | TimeoutException ex) {
            throw new ServiceUnavailableException("The message broker is not reachable", ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new ServiceUnavailableException("The replay was interrupted", ex);
        }
        int moved = replayed;
        depth.updateAndGet(current -> Math.max(0, current - moved));
        return moved;
    }
}
