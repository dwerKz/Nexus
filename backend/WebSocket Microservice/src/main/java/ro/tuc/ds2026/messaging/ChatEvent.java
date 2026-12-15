package ro.tuc.ds2026.messaging;

import java.util.UUID;

public record ChatEvent(UUID messageId, UUID conversationUserId, String username, String source,
                        String senderName, String text, String sentAt) { }
