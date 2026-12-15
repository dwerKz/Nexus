package ro.tuc.ds2026.messaging;

import java.nio.charset.StandardCharsets;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

import jakarta.annotation.PreDestroy;

@Component
public class ChatEventRelay {
    private final SimpMessagingTemplate template;
    private final FanoutListener listener;

    public ChatEventRelay(@Qualifier("syncBroker") BrokerSettings settings, SimpMessagingTemplate template) {
        this.template = template;
        this.listener = new FanoutListener(settings, "ws-chat", ChatTopology.EVENTS_EXCHANGE, this::handle);
    }

    @EventListener(ApplicationReadyEvent.class)
    public void start() {
        listener.start();
    }

    @PreDestroy
    public void stop() {
        listener.stop();
    }

    void handle(byte[] body) {
        ChatEvent event = Json.read(body, ChatEvent.class);
        if (event.conversationUserId() == null) {
            throw new IllegalArgumentException("Chat event without a conversation");
        }
        String json = new String(body, StandardCharsets.UTF_8);
        template.convertAndSendToUser(event.conversationUserId().toString(), "/queue/chat", json);
        template.convertAndSend("/topic/admin/chat", json);
    }
}
