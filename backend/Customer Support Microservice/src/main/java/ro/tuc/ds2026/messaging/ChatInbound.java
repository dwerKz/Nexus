package ro.tuc.ds2026.messaging;

import java.util.UUID;

public record ChatInbound(UUID messageId, UUID senderId, String senderName, String senderRole,
                          UUID conversationUserId, String text, String sentAt) { }
