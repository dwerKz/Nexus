package ro.tuc.ds2026.entities;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

@Entity
@Table(name = "chat_messages",
        indexes = @Index(name = "idx_chat_conversation_time", columnList = "conversation_user_id, sent_at"))
public class ChatMessage {
    @Id
    private UUID id;

    @Column(name = "conversation_user_id", nullable = false)
    private UUID conversationUserId;

    @Column(name = "sender_id")
    private UUID senderId;

    @Column(name = "sender_name", length = 120)
    private String senderName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MessageSource source;

    @Column(nullable = false, length = 2000)
    private String text;

    @Column(name = "sent_at", nullable = false)
    private Instant sentAt;

    public ChatMessage() { }

    public ChatMessage(UUID id, UUID conversationUserId, UUID senderId, String senderName, MessageSource source,
                       String text, Instant sentAt) {
        this.id = id;
        this.conversationUserId = conversationUserId;
        this.senderId = senderId;
        this.senderName = senderName;
        this.source = source;
        this.text = text;
        this.sentAt = sentAt;
    }

    public UUID getId() { return id; }

    public UUID getConversationUserId() { return conversationUserId; }

    public UUID getSenderId() { return senderId; }

    public String getSenderName() { return senderName; }

    public MessageSource getSource() { return source; }

    public String getText() { return text; }

    public Instant getSentAt() { return sentAt; }
}
