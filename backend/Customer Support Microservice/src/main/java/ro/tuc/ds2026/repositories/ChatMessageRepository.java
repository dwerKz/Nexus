package ro.tuc.ds2026.repositories;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.tuc.ds2026.entities.ChatMessage;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, UUID> {

    List<ChatMessage> findTop200ByConversationUserIdOrderBySentAtDesc(UUID conversationUserId);
}
