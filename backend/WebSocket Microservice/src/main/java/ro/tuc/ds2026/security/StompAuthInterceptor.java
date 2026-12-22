package ro.tuc.ds2026.security;

import java.security.Principal;
import java.util.Set;

import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

import io.jsonwebtoken.JwtException;

@Component
public class StompAuthInterceptor implements ChannelInterceptor {
    public static final String SEND_DESTINATION = "/app/chat.send";
    public static final String ADMIN_CHAT_TOPIC = "/topic/admin/chat";
    public static final String NEXUS_TOPIC = "/topic/nexus";
    public static final Set<String> ADMIN_DESTINATIONS = Set.of(ADMIN_CHAT_TOPIC);
    public static final Set<String> STAFF_DESTINATIONS = Set.of(NEXUS_TOPIC);
    public static final Set<String> USER_DESTINATIONS =
            Set.of("/user/queue/notifications", "/user/queue/chat", "/user/queue/errors");

    private final JwtVerifier verifier;

    public StompAuthInterceptor(JwtVerifier verifier) {
        this.verifier = verifier;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null) {
            return message;
        }
        StompCommand command = accessor.getCommand();
        switch (command) {
            case CONNECT, STOMP -> authenticate(accessor);
            case SUBSCRIBE -> authorizeSubscription(accessor);
            case SEND -> authorizeSend(accessor);
            default -> { }
        }
        return message;
    }

    private void authenticate(StompHeaderAccessor accessor) {
        String header = accessor.getFirstNativeHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            throw new MessagingException("Missing bearer token");
        }
        try {
            accessor.setUser(verifier.verify(header.substring(7)));
        } catch (JwtException | IllegalArgumentException ex) {
            throw new MessagingException("Invalid token");
        }
    }

    private void authorizeSubscription(StompHeaderAccessor accessor) {
        SessionUser user = userOf(accessor);
        String destination = accessor.getDestination();
        if (destination != null && USER_DESTINATIONS.contains(destination)) {
            return;
        }
        if (destination != null && ADMIN_DESTINATIONS.contains(destination) && user.isAdmin()) {
            return;
        }
        if (destination != null && STAFF_DESTINATIONS.contains(destination) && (user.isAdmin() || user.isAnalyst())) {
            return;
        }
        throw new MessagingException("Subscription not allowed: " + destination);
    }

    private void authorizeSend(StompHeaderAccessor accessor) {
        SessionUser user = userOf(accessor);
        if (user.isAnalyst()) {
            throw new MessagingException("Read-only accounts cannot send messages");
        }
        if (!SEND_DESTINATION.equals(accessor.getDestination())) {
            throw new MessagingException("Destination not allowed: " + accessor.getDestination());
        }
    }

    private SessionUser userOf(StompHeaderAccessor accessor) {
        Principal principal = accessor.getUser();
        if (!(principal instanceof SessionUser user)) {
            throw new MessagingException("Not authenticated");
        }
        if (user.isExpired()) {
            throw new MessagingException("Token expired");
        }
        return user;
    }
}
