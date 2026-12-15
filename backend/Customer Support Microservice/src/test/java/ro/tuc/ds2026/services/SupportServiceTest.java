package ro.tuc.ds2026.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import ro.tuc.ds2026.entities.ChatMessage;
import ro.tuc.ds2026.entities.Conversation;
import ro.tuc.ds2026.entities.MessageSource;
import ro.tuc.ds2026.messaging.ChatEvent;
import ro.tuc.ds2026.messaging.ChatEventPublisher;
import ro.tuc.ds2026.messaging.ChatInbound;
import ro.tuc.ds2026.repositories.ChatMessageRepository;
import ro.tuc.ds2026.repositories.ConversationRepository;

class SupportServiceTest {
    private final ChatMessageRepository messages = mock(ChatMessageRepository.class);
    private final ConversationRepository conversations = mock(ConversationRepository.class);
    private final AiAssistant assistant = mock(AiAssistant.class);
    private final ChatEventPublisher publisher = mock(ChatEventPublisher.class);
    private final SupportService service = new SupportService(messages, conversations, new RuleEngine(), assistant, publisher, 10);

    private final UUID clientId = UUID.randomUUID();
    private final UUID adminId = UUID.randomUUID();

    @BeforeEach
    void stubRepositories() {
        when(messages.save(any(ChatMessage.class))).thenAnswer(call -> call.getArgument(0));
        when(conversations.save(any(Conversation.class))).thenAnswer(call -> call.getArgument(0));
        when(conversations.findById(clientId)).thenReturn(Optional.empty());
    }

    private ChatInbound fromClient(String text) {
        return new ChatInbound(UUID.randomUUID(), clientId, "alice", "CLIENT", clientId, text, Instant.now().toString());
    }

    private ChatInbound fromAdmin(String text) {
        return new ChatInbound(UUID.randomUUID(), adminId, "boss", "ADMIN", clientId, text, Instant.now().toString());
    }

    private List<ChatMessage> savedMessages(int expected) {
        ArgumentCaptor<ChatMessage> captor = ArgumentCaptor.forClass(ChatMessage.class);
        verify(messages, times(expected)).save(captor.capture());
        return captor.getAllValues();
    }

    @Test
    void messageMatchingARuleGetsAPredefinedAnswer() {
        service.handle(fromClient("hello"));

        List<ChatMessage> saved = savedMessages(2);
        assertEquals(MessageSource.USER, saved.get(0).getSource());
        assertEquals(MessageSource.BOT_RULE, saved.get(1).getSource());
        assertTrue(saved.get(1).getText().contains("support assistant"));
        verify(publisher, times(2)).publish(any(ChatEvent.class));
        verify(assistant, never()).reply(any());
    }

    @Test
    void messageWithoutARuleIsForwardedToTheAiAssistant() {
        when(assistant.reply("what is the capital of France")).thenReturn(Optional.of("Paris."));

        service.handle(fromClient("what is the capital of France"));

        List<ChatMessage> saved = savedMessages(2);
        assertEquals(MessageSource.BOT_AI, saved.get(1).getSource());
        assertEquals("Paris.", saved.get(1).getText());
    }

    @Test
    void unavailableAssistantFallsBackToTheAdministratorNotice() {
        when(assistant.reply(any())).thenReturn(Optional.empty());

        service.handle(fromClient("what is the capital of France"));

        List<ChatMessage> saved = savedMessages(2);
        assertEquals(MessageSource.BOT_RULE, saved.get(1).getSource());
        assertEquals(SupportService.FALLBACK, saved.get(1).getText());
    }

    @Test
    void botReplyIsNotBeforeTheMessageItAnswers() {
        service.handle(fromClient("hello"));

        List<ChatMessage> saved = savedMessages(2);
        assertTrue(saved.get(1).getSentAt().isAfter(saved.get(0).getSentAt()));
    }

    @Test
    void administratorMessageIsStoredAndForwardedWithoutABotReply() {
        service.handle(fromAdmin("How can I help?"));

        List<ChatMessage> saved = savedMessages(1);
        assertEquals(MessageSource.ADMIN, saved.get(0).getSource());
        assertEquals(clientId, saved.get(0).getConversationUserId());
        verify(publisher, times(1)).publish(any(ChatEvent.class));
        verify(assistant, never()).reply(any());
    }

    @Test
    void botStaysSilentWhileAnAdministratorIsActive() {
        Conversation active = new Conversation(clientId);
        active.setUsername("alice");
        active.setLastAdminReplyAt(Instant.now().minusSeconds(60));
        when(conversations.findById(clientId)).thenReturn(Optional.of(active));

        service.handle(fromClient("hello"));

        List<ChatMessage> saved = savedMessages(1);
        assertEquals(MessageSource.USER, saved.get(0).getSource());
        verify(publisher, times(1)).publish(any(ChatEvent.class));
    }

    @Test
    void botAnswersAgainAfterTheAdministratorWentQuiet() {
        Conversation quiet = new Conversation(clientId);
        quiet.setLastAdminReplyAt(Instant.now().minusSeconds(3600));
        when(conversations.findById(clientId)).thenReturn(Optional.of(quiet));

        service.handle(fromClient("hello"));

        savedMessages(2);
    }

    @Test
    void conversationRemembersTheUserAndTheLastMessage() {
        service.handle(fromClient("hello"));

        ArgumentCaptor<Conversation> captor = ArgumentCaptor.forClass(Conversation.class);
        verify(conversations, times(2)).save(captor.capture());
        Conversation last = captor.getAllValues().get(1);
        assertEquals("alice", last.getUsername());
        assertTrue(last.getLastMessageText().contains("support assistant"));
    }

    @Test
    void clientCannotWriteInAnotherConversation() {
        ChatInbound forged = new ChatInbound(UUID.randomUUID(), clientId, "alice", "CLIENT", UUID.randomUUID(),
                "hello", Instant.now().toString());

        assertThrows(IllegalArgumentException.class, () -> service.handle(forged));
        verify(messages, never()).save(any());
    }

    @Test
    void invalidMessagesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> service.handle(fromClient("   ")));
        assertThrows(IllegalArgumentException.class, () -> service.handle(fromClient("x".repeat(1001))));
        assertThrows(IllegalArgumentException.class, () -> service.handle(new ChatInbound(UUID.randomUUID(), clientId,
                "alice", "GUEST", clientId, "hello", null)));
        assertThrows(IllegalArgumentException.class, () -> service.handle(new ChatInbound(null, clientId,
                "alice", "CLIENT", clientId, "hello", null)));
    }

    @Test
    void replyIdIsStableForTheSameMessage() {
        UUID id = UUID.randomUUID();
        assertEquals(SupportService.replyId(id), SupportService.replyId(id));
    }
}
