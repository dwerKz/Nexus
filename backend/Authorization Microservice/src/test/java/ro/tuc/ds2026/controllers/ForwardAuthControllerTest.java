package ro.tuc.ds2026.controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.UUID;

import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import ro.tuc.ds2026.services.AuthService;

class ForwardAuthControllerTest {
    private final AuthService service = mock(AuthService.class);
    private final ForwardAuthController controller = new ForwardAuthController(service);

    private void loginAs(UUID userId, String role) {
        Claims claims = mock(Claims.class);
        when(claims.getSubject()).thenReturn(userId.toString());
        when(claims.get("role", String.class)).thenReturn(role);
        when(service.claims("valid")).thenReturn(claims);
    }

    @Test
    void missingTokenReturns401() {
        ResponseEntity<Void> response = controller.validate(null, "/api/users", "GET");
        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
    }

    @Test
    void internalUserRouteIsBlocked() {
        loginAs(UUID.randomUUID(), "ADMIN");

        ResponseEntity<Void> response = controller.validate("Bearer valid", "/api/users/internal/profile", "POST");

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    }

    @Test
    void routeWithASharedPrefixIsNotAllowed() {
        loginAs(UUID.randomUUID(), "ADMIN");

        ResponseEntity<Void> response = controller.validate("Bearer valid", "/api/usersfoo", "GET");

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    }

    @Test
    void clientCannotReadNexus() {
        loginAs(UUID.randomUUID(), "CLIENT");

        ResponseEntity<Void> response = controller.validate("Bearer valid", "/api/nexus/overview", "GET");

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    }

    @Test
    void adminReadsNexus() {
        loginAs(UUID.randomUUID(), "ADMIN");

        ResponseEntity<Void> response = controller.validate("Bearer valid", "/api/nexus/overview", "GET");

        assertEquals(HttpStatus.OK, response.getStatusCode());
    }

    @Test
    void clientReadsOwnConversation() {
        UUID id = UUID.randomUUID();
        loginAs(id, "CLIENT");

        ResponseEntity<Void> response = controller.validate(
                "Bearer valid", "/api/support/history?userId=" + id, "GET");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("CLIENT", response.getHeaders().getFirst("X-User-Role"));
    }

    @Test
    void clientCannotReadAnotherConversation() {
        loginAs(UUID.randomUUID(), "CLIENT");

        ResponseEntity<Void> response = controller.validate(
                "Bearer valid", "/api/support/history?userId=" + UUID.randomUUID(), "GET");

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    }

    @Test
    void clientCannotListConversations() {
        loginAs(UUID.randomUUID(), "CLIENT");

        ResponseEntity<Void> response = controller.validate("Bearer valid", "/api/support/conversations", "GET");

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    }

    @Test
    void adminListsConversationsAndReadsAnyHistory() {
        loginAs(UUID.randomUUID(), "ADMIN");

        assertEquals(HttpStatus.OK,
                controller.validate("Bearer valid", "/api/support/conversations", "GET").getStatusCode());
        assertEquals(HttpStatus.OK, controller.validate(
                "Bearer valid", "/api/support/history?userId=" + UUID.randomUUID(), "GET").getStatusCode());
    }

    @Test
    void analystReadsNexus() {
        loginAs(UUID.randomUUID(), "ANALYST");

        ResponseEntity<Void> response = controller.validate("Bearer valid", "/api/nexus/alerts?page=0", "GET");

        assertEquals(HttpStatus.OK, response.getStatusCode());
    }

    @Test
    void analystCannotChangeAnything() {
        loginAs(UUID.randomUUID(), "ANALYST");

        assertEquals(HttpStatus.FORBIDDEN,
                controller.validate("Bearer valid", "/api/nexus/alerts/1/status", "PUT").getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN,
                controller.validate("Bearer valid", "/api/nexus/hosts", "POST").getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN,
                controller.validate("Bearer valid", "/api/nexus/dead-letters/replay", "POST").getStatusCode());
    }

    @Test
    void analystCannotReadUsersOrSupport() {
        loginAs(UUID.randomUUID(), "ANALYST");

        assertEquals(HttpStatus.FORBIDDEN, controller.validate("Bearer valid", "/api/users", "GET").getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, controller.validate("Bearer valid", "/api/support/conversations", "GET").getStatusCode());
    }

    @Test
    void hostIngestionIsNotReachableWithAUserToken() {
        loginAs(UUID.randomUUID(), "ADMIN");

        ResponseEntity<Void> response = controller.validate("Bearer valid", "/api/ingest/telemetry", "POST");

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    }
}
