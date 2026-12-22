package ro.tuc.ds2026.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.Envelope;
import com.rabbitmq.client.GetResponse;
import com.rabbitmq.client.MessageProperties;
import com.rabbitmq.client.ShutdownSignalException;
import com.rabbitmq.client.impl.AMQImpl;

import io.micrometer.core.instrument.MeterRegistry;
import ro.tuc.ds2026.controllers.handlers.exceptions.model.ServiceUnavailableException;

class DeadLetterServiceTest {
    private final Connection connection = mock(Connection.class);
    private final Channel channel = mock(Channel.class);
    private DeadLetterService service;

    @SuppressWarnings("unchecked")
    @BeforeEach
    void setUp() throws Exception {
        when(connection.createChannel()).thenReturn(channel);
        service = new DeadLetterService(() -> connection, "nexus.events", mock(ObjectProvider.class));
    }

    private GetResponse message(long tag, String body) {
        return new GetResponse(new Envelope(tag, false, "", "ingest.dead"), null, body.getBytes(), 0);
    }

    @Test
    void theQueueDepthIsReadAndCached() throws Exception {
        AMQP.Queue.DeclareOk declared = mock(AMQP.Queue.DeclareOk.class);
        when(declared.getMessageCount()).thenReturn(7);
        when(channel.queueDeclarePassive("ingest.dead")).thenReturn(declared);

        assertEquals(7, service.count());
        assertEquals(7, service.cached());
    }

    @Test
    void aMissingQueueMeansNoDeadLetters() throws Exception {
        ShutdownSignalException closed = new ShutdownSignalException(false, false,
                new AMQImpl.Channel.Close(404, "NOT_FOUND", 0, 0), channel);
        when(channel.queueDeclarePassive("ingest.dead")).thenThrow(new IOException(closed));

        assertEquals(0, service.count());
    }

    @Test
    void anUnreachableBrokerIsReportedAsUnavailable() {
        DeadLetterService offline = new DeadLetterService(() -> {
            throw new IOException("refused");
        }, "nexus.events", mock(ObjectProvider.class));

        assertThrows(ServiceUnavailableException.class, offline::count);
    }

    @Test
    void replayedMessagesGoBackToTheSourceQueueAndAreAcknowledged() throws Exception {
        when(channel.basicGet("ingest.dead", false)).thenReturn(message(1, "a"), message(2, "b"), null);

        int replayed = service.replay(10);

        assertEquals(2, replayed);
        verify(channel).basicPublish(eq(""), eq("nexus.events"), eq(MessageProperties.PERSISTENT_BASIC), eq("a".getBytes()));
        verify(channel).basicPublish(eq(""), eq("nexus.events"), eq(MessageProperties.PERSISTENT_BASIC), eq("b".getBytes()));
        verify(channel).basicAck(1L, false);
        verify(channel).basicAck(2L, false);
    }

    @Test
    void theReplayStopsAtTheRequestedLimit() throws Exception {
        when(channel.basicGet("ingest.dead", false)).thenReturn(message(1, "a"), message(2, "b"), message(3, "c"));

        assertEquals(2, service.replay(2));

        verify(channel, times(2)).basicGet("ingest.dead", false);
        verify(channel, never()).basicAck(3L, false);
    }

    @Test
    void aMessageThatCannotBeRepublishedIsNotAcknowledged() throws Exception {
        when(channel.basicGet("ingest.dead", false)).thenReturn(message(1, "a"));
        org.mockito.Mockito.doThrow(new IOException("closed")).when(channel)
                .basicPublish(eq(""), eq("nexus.events"), eq(MessageProperties.PERSISTENT_BASIC), eq("a".getBytes()));

        assertThrows(ServiceUnavailableException.class, () -> service.replay(5));

        verify(channel, never()).basicAck(1L, false);
    }
}
