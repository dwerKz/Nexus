package ro.tuc.ds2026.messaging;

import java.util.UUID;

import ro.tuc.ds2026.entities.ChatMessage;
import ro.tuc.ds2026.entities.MessageSource;

public record ChatEvent(UUID messageId, UUID conversationUserId, String username, MessageSource source,
                        String senderName, String text, String sentAt) {

    public static ChatEvent of(ChatMessage message, String username) {
        return new ChatEvent(message.getId(), message.getConversationUserId(), username, message.getSource(),
                message.getSenderName(), message.getText(), message.getSentAt().toString());
    }
}
