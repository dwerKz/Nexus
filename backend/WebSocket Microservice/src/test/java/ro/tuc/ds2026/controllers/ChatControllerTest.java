package ro.tuc.ds2026.controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import ro.tuc.ds2026.controllers.ChatController.ChatSend;
import ro.tuc.ds2026.messaging.ChatGateway;
import ro.tuc.ds2026.messaging.ChatInbound;
import ro.tuc.ds2026.security.SessionUser;

class ChatControllerTest {
    private final ChatGateway gateway = mock(ChatGateway.class);
    private final SimpMessagingTemplate template = mock(SimpMessagingTemplate.class);
    private final ChatController controller = new ChatController(gateway, template);
    private final UUID userId = UUID.randomUUID();

    private SessionUser user(String role) {
        return new SessionUser(userId.toString(), "alice", role, Instant.now().plusSeconds(600));
    }

    private static byte[] body(String json) {
        return json.getBytes(StandardCharsets.UTF_8);
    }

    @Test
    void clientMessageAlwaysBelongsToTheConversationOfTheSender() {
        UUID other = UUID.randomUUID();

        ChatInbound inbound = controller.toInbound(user("CLIENT"), new ChatSend("  hello  ", other.toString()));

        assertEquals(userId, inbound.conversationUserId());
        assertEquals(userId, inbound.senderId());
        assertEquals("hello", inbound.text());
        assertEquals("CLIENT", inbound.senderRole());
    }

    @Test
    void administratorChoosesTheConversation() {
        UUID target = UUID.randomUUID();

        ChatInbound inbound = controller.toInbound(user("ADMIN"), new ChatSend("hi there", target.toString()));

        assertEquals(target, inbound.conversationUserId());
        assertEquals(userId, inbound.senderId());
        assertEquals("ADMIN", inbound.senderRole());
    }

    @Test
    void administratorMustProvideTheConversation() {
        assertThrows(IllegalArgumentException.class, () -> controller.toInbound(user("ADMIN"), new ChatSend("hi", null)));
    }

    @Test
    void emptyAndTooLongMessagesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> controller.toInbound(user("CLIENT"), new ChatSend("   ", null)));
        assertThrows(IllegalArgumentException.class,
                () -> controller.toInbound(user("CLIENT"), new ChatSend("x".repeat(1001), null)));
    }

    @Test
    void validMessageIsPublishedToTheQueue() {
        when(gateway.publish(any())).thenReturn(true);

        controller.send(body("{\"text\":\"hello\"}"), user("CLIENT"));

        ArgumentCaptor<ChatInbound> captured = ArgumentCaptor.forClass(ChatInbound.class);
        verify(gateway).publish(captured.capture());
        assertEquals("hello", captured.getValue().text());
        verify(template, never()).convertAndSendToUser(any(), any(), any(Object.class));
    }

    @Test
    void invalidPayloadIsReportedToTheSender() {
        controller.send(body("not json"), user("CLIENT"));

        verify(gateway, never()).publish(any());
        verify(template).convertAndSendToUser(eq(userId.toString()), eq("/queue/errors"), any(Object.class));
    }

    @Test
    void undeliverableMessageIsReportedToTheSender() {
        when(gateway.publish(any())).thenReturn(false);

        controller.send(body("{\"text\":\"hello\"}"), user("CLIENT"));

        verify(template).convertAndSendToUser(eq(userId.toString()), eq("/queue/errors"), any(Object.class));
    }
}
