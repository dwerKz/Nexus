package ro.tuc.ds2026.services;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.tuc.ds2026.dtos.ConversationDTO;
import ro.tuc.ds2026.entities.ChatMessage;
import ro.tuc.ds2026.entities.Conversation;
import ro.tuc.ds2026.entities.MessageSource;
import ro.tuc.ds2026.messaging.ChatEvent;
import ro.tuc.ds2026.messaging.ChatEventPublisher;
import ro.tuc.ds2026.messaging.ChatInbound;
import ro.tuc.ds2026.repositories.ChatMessageRepository;
import ro.tuc.ds2026.repositories.ConversationRepository;

@Service
public class SupportService {
    static final String ROLE_ADMIN = "ADMIN";
    static final String ROLE_CLIENT = "CLIENT";
    static final String BOT_NAME = "Support bot";
    static final String FALLBACK = "I could not find an answer to that. Your message was forwarded to an administrator, who will reply here.";
    static final int MAX_LENGTH = 1000;
    static final int PREVIEW_LENGTH = 200;

    public record Reply(MessageSource source, String text) { }

    private final ChatMessageRepository messages;
    private final ConversationRepository conversations;
    private final RuleEngine rules;
    private final AiAssistant assistant;
    private final ChatEventPublisher publisher;
    private final Duration handoff;

    public SupportService(ChatMessageRepository messages, ConversationRepository conversations, RuleEngine rules,
                          AiAssistant assistant, ChatEventPublisher publisher,
                          @Value("${support.handoff-minutes:10}") long handoffMinutes) {
        this.messages = messages;
        this.conversations = conversations;
        this.rules = rules;
        this.assistant = assistant;
        this.publisher = publisher;
        this.handoff = Duration.ofMinutes(handoffMinutes);
    }

    public void handle(ChatInbound inbound) {
        String text = validate(inbound);
        boolean fromAdmin = ROLE_ADMIN.equals(inbound.senderRole());
        UUID conversationId = inbound.conversationUserId();
        Instant sentAt = parseTime(inbound.sentAt());

        Conversation conversation = conversations.findById(conversationId)
                .orElseGet(() -> new Conversation(conversationId));
        boolean humanActive = isHumanActive(conversation);
        if (fromAdmin) {
            conversation.setLastAdminReplyAt(sentAt);
        } else {
            conversation.setUsername(inbound.senderName());
        }

        ChatMessage stored = messages.save(new ChatMessage(inbound.messageId(), conversationId, inbound.senderId(),
                inbound.senderName(), fromAdmin ? MessageSource.ADMIN : MessageSource.USER, text, sentAt));
        touch(conversation, stored);
        publisher.publish(ChatEvent.of(stored, conversation.getUsername()));

        if (fromAdmin || humanActive) {
            return;
        }

        Reply reply = answer(text);
        Instant replyTime = Instant.now();
        if (!replyTime.isAfter(sentAt)) {
            replyTime = sentAt.plusMillis(1);
        }
        ChatMessage bot = messages.save(new ChatMessage(replyId(inbound.messageId()), conversationId, null,
                BOT_NAME, reply.source(), reply.text(), replyTime));
        touch(conversation, bot);
        publisher.publish(ChatEvent.of(bot, conversation.getUsername()));
    }

    @Transactional(readOnly = true)
    public List<ChatEvent> history(UUID userId) {
        String username = conversations.findById(userId).map(Conversation::getUsername).orElse(null);
        List<ChatMessage> latest = new ArrayList<>(messages.findTop200ByConversationUserIdOrderBySentAtDesc(userId));
        Collections.reverse(latest);
        return latest.stream().map(message -> ChatEvent.of(message, username)).toList();
    }

    @Transactional(readOnly = true)
    public List<ConversationDTO> listConversations() {
        return conversations.findAllByOrderByLastMessageAtDesc().stream()
                .map(c -> new ConversationDTO(c.getUserId(), c.getUsername(), c.getLastMessageText(),
                        c.getLastMessageAt().toString()))
                .toList();
    }

    Reply answer(String text) {
        Optional<String> byRule = rules.match(text);
        if (byRule.isPresent()) {
            return new Reply(MessageSource.BOT_RULE, byRule.get());
        }
        Optional<String> byAi = assistant.reply(text);
        if (byAi.isPresent()) {
            return new Reply(MessageSource.BOT_AI, byAi.get());
        }
        return new Reply(MessageSource.BOT_RULE, FALLBACK);
    }

    private boolean isHumanActive(Conversation conversation) {
        Instant last = conversation.getLastAdminReplyAt();
        return last != null && last.plus(handoff).isAfter(Instant.now());
    }

    private void touch(Conversation conversation, ChatMessage message) {
        conversation.setLastMessageAt(message.getSentAt());
        String text = message.getText();
        conversation.setLastMessageText(text.length() > PREVIEW_LENGTH ? text.substring(0, PREVIEW_LENGTH) : text);
        conversations.save(conversation);
    }

    private static String validate(ChatInbound inbound) {
        if (inbound.messageId() == null || inbound.senderId() == null || inbound.conversationUserId() == null
                || inbound.senderRole() == null || inbound.text() == null) {
            throw new IllegalArgumentException("Incomplete chat message");
        }
        boolean admin = ROLE_ADMIN.equals(inbound.senderRole());
        boolean client = ROLE_CLIENT.equals(inbound.senderRole());
        if (!admin && !client) {
            throw new IllegalArgumentException("Unknown sender role: " + inbound.senderRole());
        }
        if (client && !inbound.senderId().equals(inbound.conversationUserId())) {
            throw new IllegalArgumentException("A client can only write in its own conversation");
        }
        String text = inbound.text().trim();
        if (text.isEmpty() || text.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("A message must have between 1 and " + MAX_LENGTH + " characters");
        }
        return text;
    }

    private static Instant parseTime(String value) {
        try {
            return value == null ? Instant.now() : Instant.parse(value);
        } catch (DateTimeParseException ex) {
            return Instant.now();
        }
    }

    static UUID replyId(UUID messageId) {
        return UUID.nameUUIDFromBytes(("reply:" + messageId).getBytes(StandardCharsets.UTF_8));
    }
}
