package ro.tuc.ds2026.controllers;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ro.tuc.ds2026.dtos.ConversationDTO;
import ro.tuc.ds2026.entities.MessageSource;
import ro.tuc.ds2026.messaging.ChatEvent;
import ro.tuc.ds2026.services.SupportService;

@WebMvcTest(SupportController.class)
class SupportControllerTest {
    @Autowired MockMvc mockMvc;
    @MockitoBean SupportService service;

    @Test
    void returnsTheHistoryOfAConversation() throws Exception {
        UUID userId = UUID.randomUUID();
        ChatEvent event = new ChatEvent(UUID.randomUUID(), userId, "alice", MessageSource.USER, "alice", "hello",
                "2026-11-10T10:00:00Z");
        when(service.history(userId)).thenReturn(List.of(event));

        mockMvc.perform(get("/support/history?userId=" + userId)
                        .header("X-User-Id", userId.toString())
                        .header("X-User-Role", "CLIENT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].text").value("hello"))
                .andExpect(jsonPath("$[0].source").value("USER"));
    }

    @Test
    void clientCannotReadAnotherConversation() throws Exception {
        mockMvc.perform(get("/support/history?userId=" + UUID.randomUUID())
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", "CLIENT"))
                .andExpect(status().isForbidden());
    }

    @Test
    void administratorReadsAnyConversation() throws Exception {
        UUID userId = UUID.randomUUID();
        when(service.history(userId)).thenReturn(List.of());

        mockMvc.perform(get("/support/history?userId=" + userId)
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", "ADMIN"))
                .andExpect(status().isOk());
    }

    @Test
    void administratorListsTheConversations() throws Exception {
        UUID userId = UUID.randomUUID();
        when(service.listConversations()).thenReturn(List.of(
                new ConversationDTO(userId, "alice", "hello", "2026-11-10T10:00:00Z")));

        mockMvc.perform(get("/support/conversations").header("X-User-Role", "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].username").value("alice"));
    }

    @Test
    void clientCannotListTheConversations() throws Exception {
        mockMvc.perform(get("/support/conversations").header("X-User-Role", "CLIENT"))
                .andExpect(status().isForbidden());
    }

    @Test
    void missingUserIdReturns400() throws Exception {
        mockMvc.perform(get("/support/history")).andExpect(status().isBadRequest());
    }
}
