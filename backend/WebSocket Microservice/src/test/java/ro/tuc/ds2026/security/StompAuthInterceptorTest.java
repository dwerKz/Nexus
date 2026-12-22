package ro.tuc.ds2026.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.messaging.support.MessageHeaderAccessor;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

class StompAuthInterceptorTest {
    private static final String SECRET = "unit-test-secret-with-at-least-32-bytes-long";

    private final StompAuthInterceptor interceptor = new StompAuthInterceptor(new JwtVerifier(SECRET));
    private final MessageChannel channel = mock(MessageChannel.class);
    private final UUID userId = UUID.randomUUID();

    private String token(String role, long lifetimeMillis) {
        return Jwts.builder()
                .subject(userId.toString())
                .claim("username", "alice")
                .claim("role", role)
                .expiration(new Date(System.currentTimeMillis() + lifetimeMillis))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
                .compact();
    }

    private SessionUser session(String role) {
        return new SessionUser(userId.toString(), "alice", role, Instant.now().plusSeconds(600));
    }

    private Message<byte[]> frame(StompCommand command, String destination, String bearer, Principal user) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(command);
        if (destination != null) {
            accessor.setDestination(destination);
        }
        if (bearer != null) {
            accessor.addNativeHeader("Authorization", "Bearer " + bearer);
        }
        if (user != null) {
            accessor.setUser(user);
        }
        accessor.setLeaveMutable(true);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }

    @Test
    void connectWithAValidTokenAuthenticatesTheSession() {
        Message<byte[]> connect = frame(StompCommand.CONNECT, null, token("CLIENT", 60_000), null);

        interceptor.preSend(connect, channel);

        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(connect, StompHeaderAccessor.class);
        assertTrue(accessor.getUser() instanceof SessionUser);
        assertEquals(userId.toString(), accessor.getUser().getName());
    }

    @Test
    void connectWithoutATokenIsRejected() {
        assertThrows(MessagingException.class,
                () -> interceptor.preSend(frame(StompCommand.CONNECT, null, null, null), channel));
    }

    @Test
    void connectWithATamperedTokenIsRejected() {
        String tampered = token("CLIENT", 60_000) + "x";
        assertThrows(MessagingException.class,
                () -> interceptor.preSend(frame(StompCommand.CONNECT, null, tampered, null), channel));
    }

    @Test
    void connectWithAnExpiredTokenIsRejected() {
        String expired = token("CLIENT", -60_000);
        assertThrows(MessagingException.class,
                () -> interceptor.preSend(frame(StompCommand.CONNECT, null, expired, null), channel));
    }

    @Test
    void connectWithAnUnknownRoleIsRejected() {
        String unknown = token("GUEST", 60_000);
        assertThrows(MessagingException.class,
                () -> interceptor.preSend(frame(StompCommand.CONNECT, null, unknown, null), channel));
    }

    @Test
    void clientMaySubscribeToItsOwnQueues() {
        interceptor.preSend(frame(StompCommand.SUBSCRIBE, "/user/queue/chat", null, session("CLIENT")), channel);
        interceptor.preSend(frame(StompCommand.SUBSCRIBE, "/user/queue/notifications", null, session("CLIENT")), channel);
    }

    @Test
    void clientCannotSubscribeToTheAdminTopic() {
        assertThrows(MessagingException.class, () -> interceptor.preSend(
                frame(StompCommand.SUBSCRIBE, "/topic/admin/chat", null, session("CLIENT")), channel));
    }

    @Test
    void adminMaySubscribeToTheAdminTopic() {
        interceptor.preSend(frame(StompCommand.SUBSCRIBE, "/topic/admin/chat", null, session("ADMIN")), channel);
    }

    @Test
    void adminMaySubscribeToTheNexusTopic() {
        interceptor.preSend(frame(StompCommand.SUBSCRIBE, "/topic/nexus", null, session("ADMIN")), channel);
    }

    @Test
    void analystMaySubscribeToTheNexusTopicButNotToTheAdminChat() {
        interceptor.preSend(frame(StompCommand.SUBSCRIBE, "/topic/nexus", null, session("ANALYST")), channel);

        assertThrows(MessagingException.class, () -> interceptor.preSend(
                frame(StompCommand.SUBSCRIBE, "/topic/admin/chat", null, session("ANALYST")), channel));
    }

    @Test
    void clientCannotSubscribeToTheNexusTopic() {
        assertThrows(MessagingException.class, () -> interceptor.preSend(
                frame(StompCommand.SUBSCRIBE, "/topic/nexus", null, session("CLIENT")), channel));
    }

    @Test
    void subscriptionWithoutASessionUserIsRejected() {
        assertThrows(MessagingException.class, () -> interceptor.preSend(
                frame(StompCommand.SUBSCRIBE, "/user/queue/chat", null, null), channel));
    }

    @Test
    void clientCannotPublishDirectlyToATopic() {
        assertThrows(MessagingException.class, () -> interceptor.preSend(
                frame(StompCommand.SEND, "/topic/admin/chat", null, session("CLIENT")), channel));
    }

    @Test
    void clientMaySendToTheChatEndpoint() {
        interceptor.preSend(frame(StompCommand.SEND, "/app/chat.send", null, session("CLIENT")), channel);
    }

    @Test
    void analystCannotSendToTheChatEndpoint() {
        assertThrows(MessagingException.class, () -> interceptor.preSend(
                frame(StompCommand.SEND, "/app/chat.send", null, session("ANALYST")), channel));
    }

    @Test
    void sessionWithAnExpiredTokenCannotSend() {
        SessionUser expired = new SessionUser(userId.toString(), "alice", "CLIENT", Instant.now().minusSeconds(5));
        assertThrows(MessagingException.class, () -> interceptor.preSend(
                frame(StompCommand.SEND, "/app/chat.send", null, expired), channel));
    }
}
