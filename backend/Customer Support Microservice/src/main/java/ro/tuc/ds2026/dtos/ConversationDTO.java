package ro.tuc.ds2026.dtos;

import java.util.UUID;

public record ConversationDTO(UUID userId, String username, String lastMessage, String lastMessageAt) { }
