package ro.tuc.ds2026.controllers;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import ro.tuc.ds2026.dtos.ConversationDTO;
import ro.tuc.ds2026.messaging.ChatEvent;
import ro.tuc.ds2026.services.SupportService;

@ApiResponses({
        @ApiResponse(responseCode = "400", description = "Invalid or missing parameter"),
        @ApiResponse(responseCode = "401", description = "Missing or invalid JWT (gateway)"),
        @ApiResponse(responseCode = "403", description = "Role not allowed or another user's conversation")
})
@RestController
@Tag(name = "Support", description = "Customer support conversations")
@RequestMapping(value = "/support")
public class SupportController {
    private static final String CLIENT = "CLIENT";

    private final SupportService service;

    public SupportController(SupportService service) {
        this.service = service;
    }

    @Operation(summary = "Messages of one conversation, oldest first")
    @GetMapping("/history")
    public List<ChatEvent> history(
            @RequestParam(name = "userId") UUID userId,
            @RequestHeader(name = "X-User-Id", required = false) String callerId,
            @RequestHeader(name = "X-User-Role", required = false) String callerRole) {
        if (CLIENT.equals(callerRole) && !userId.toString().equals(callerId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Clients can only read their own conversation");
        }
        return service.history(userId);
    }

    @Operation(summary = "All conversations, newest first (administrators)")
    @GetMapping("/conversations")
    public List<ConversationDTO> conversations(
            @RequestHeader(name = "X-User-Role", required = false) String callerRole) {
        if (CLIENT.equals(callerRole)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only administrators can list conversations");
        }
        return service.listConversations();
    }
}
