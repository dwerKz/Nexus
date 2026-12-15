package ro.tuc.ds2026.controllers;

import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;

import ro.tuc.ds2026.messaging.ChatGateway;
import ro.tuc.ds2026.messaging.ChatInbound;
import ro.tuc.ds2026.messaging.Json;
import ro.tuc.ds2026.security.SessionUser;

@Controller
public class ChatController {
    private static final Logger LOGGER = LoggerFactory.getLogger(ChatController.class);
    static final int MAX_LENGTH = 1000;

    public record ChatSend(String text, String userId) { }

    private final ChatGateway gateway;
    private final SimpMessagingTemplate template;

    public ChatController(ChatGateway gateway, SimpMessagingTemplate template) {
        this.gateway = gateway;
        this.template = template;
    }

    @MessageMapping("/chat.send")
    public void send(@Payload byte[] body, Principal principal) {
        if (!(principal instanceof SessionUser user)) {
            throw new MessagingException("Not authenticated");
        }
        try {
            ChatInbound inbound = toInbound(user, Json.read(body, ChatSend.class));
            if (!gateway.publish(inbound)) {
                reject(user, "The message could not be delivered, please try again");
            }
        } catch (IllegalArgumentException ex) {
            LOGGER.warn("Rejected a chat message of user {}: {}", user.userId(), ex.getMessage());
            reject(user, ex.getMessage());
        }
    }

    ChatInbound toInbound(SessionUser user, ChatSend request) {
        String text = request.text() == null ? "" : request.text().trim();
        if (text.isEmpty() || text.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("A message must have between 1 and " + MAX_LENGTH + " characters");
        }
        UUID senderId = UUID.fromString(user.userId());
        UUID conversationId = senderId;
        if (user.isAdmin()) {
            if (request.userId() == null) {
                throw new IllegalArgumentException("userId is required when an administrator writes");
            }
            conversationId = UUID.fromString(request.userId());
        }
        return new ChatInbound(UUID.randomUUID(), senderId, user.username(), user.role(), conversationId, text,
                Instant.now().toString());
    }

    private void reject(SessionUser user, String message) {
        String json = new String(Json.toBytes(Map.of("message", message)), StandardCharsets.UTF_8);
        template.convertAndSendToUser(user.userId(), "/queue/errors", json);
    }
}
