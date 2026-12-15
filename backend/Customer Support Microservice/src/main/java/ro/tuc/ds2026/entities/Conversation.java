package ro.tuc.ds2026.entities;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "conversations")
public class Conversation {
    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Column(length = 120)
    private String username;

    @Column(name = "last_message_at", nullable = false)
    private Instant lastMessageAt = Instant.EPOCH;

    @Column(name = "last_message_text", length = 200)
    private String lastMessageText;

    @Column(name = "last_admin_reply_at")
    private Instant lastAdminReplyAt;

    public Conversation() { }

    public Conversation(UUID userId) {
        this.userId = userId;
    }

    public UUID getUserId() { return userId; }

    public String getUsername() { return username; }

    public void setUsername(String username) { this.username = username; }

    public Instant getLastMessageAt() { return lastMessageAt; }

    public void setLastMessageAt(Instant lastMessageAt) { this.lastMessageAt = lastMessageAt; }

    public String getLastMessageText() { return lastMessageText; }

    public void setLastMessageText(String lastMessageText) { this.lastMessageText = lastMessageText; }

    public Instant getLastAdminReplyAt() { return lastAdminReplyAt; }

    public void setLastAdminReplyAt(Instant lastAdminReplyAt) { this.lastAdminReplyAt = lastAdminReplyAt; }
}
