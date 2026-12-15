package ro.tuc.ds2026.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;
import ro.tuc.ds2026.services.OpenAiCompatibleAssistant.Choice;
import ro.tuc.ds2026.services.OpenAiCompatibleAssistant.ChoiceMessage;
import ro.tuc.ds2026.services.OpenAiCompatibleAssistant.Completion;

class OpenAiCompatibleAssistantTest {
    private HttpServer server;

    @AfterEach
    void stopServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    private String start(int status, String body, AtomicReference<String> authorization, AtomicReference<String> requestBody)
            throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/chat/completions", exchange -> {
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        return "http://localhost:" + server.getAddress().getPort();
    }

    @Test
    void withoutAnApiKeyTheAssistantIsDisabled() {
        OpenAiCompatibleAssistant assistant = new OpenAiCompatibleAssistant("", "http://localhost:1", "model", 5);

        assertEquals(Optional.empty(), assistant.reply("hello"));
    }

    @Test
    void replyIsReadFromTheFirstChoice() throws IOException {
        AtomicReference<String> authorization = new AtomicReference<>();
        AtomicReference<String> requestBody = new AtomicReference<>();
        String url = start(200, "{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":\" Paris. \"}}]}",
                authorization, requestBody);

        Optional<String> reply = new OpenAiCompatibleAssistant("secret", url, "test-model", 5).reply("capital of France?");

        assertEquals(Optional.of("Paris."), reply);
        assertEquals("Bearer secret", authorization.get());
        assertTrue(requestBody.get().contains("test-model"));
        assertTrue(requestBody.get().contains("capital of France?"));
    }

    @Test
    void providerErrorsAreIgnored() throws IOException {
        String url = start(404, "{\"error\":\"model not found\"}", new AtomicReference<>(), new AtomicReference<>());

        assertEquals(Optional.empty(), new OpenAiCompatibleAssistant("secret", url, "missing", 5).reply("hello"));
    }

    @Test
    void emptyCompletionsAreIgnored() {
        assertEquals(Optional.empty(), OpenAiCompatibleAssistant.extract(null));
        assertEquals(Optional.empty(), OpenAiCompatibleAssistant.extract(new Completion(null)));
        assertEquals(Optional.empty(), OpenAiCompatibleAssistant.extract(new Completion(List.of())));
        assertEquals(Optional.empty(),
                OpenAiCompatibleAssistant.extract(new Completion(List.of(new Choice(new ChoiceMessage("  "))))));
    }

    @Test
    void longRepliesAreTruncated() {
        String text = "a".repeat(OpenAiCompatibleAssistant.MAX_REPLY_LENGTH + 50);

        Optional<String> reply = OpenAiCompatibleAssistant.extract(new Completion(List.of(new Choice(new ChoiceMessage(text)))));

        assertEquals(OpenAiCompatibleAssistant.MAX_REPLY_LENGTH, reply.orElseThrow().length());
    }
}
