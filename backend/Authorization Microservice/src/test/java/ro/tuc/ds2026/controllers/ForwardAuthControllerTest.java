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
    void clientReadsOwnDevices() {
        UUID id = UUID.randomUUID();
        loginAs(id, "CLIENT");

        ResponseEntity<Void> response = controller.validate("Bearer valid", "/api/devices?userId=" + id, "GET");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(id.toString(), response.getHeaders().getFirst("X-User-Id"));
    }

    @Test
    void clientCannotReadOtherDevices() {
        loginAs(UUID.randomUUID(), "CLIENT");

        ResponseEntity<Void> response = controller.validate(
                "Bearer valid", "/api/devices?userId=" + UUID.randomUUID(), "GET");

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    }

    @Test
    void internalDeviceRouteIsBlocked() {
        loginAs(UUID.randomUUID(), "ADMIN");

        ResponseEntity<Void> response = controller.validate(
                "Bearer valid", "/api/devices/assignment/user/" + UUID.randomUUID(), "DELETE");

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    }

    @Test
    void internalUserRouteIsBlocked() {
        loginAs(UUID.randomUUID(), "ADMIN");

        ResponseEntity<Void> response = controller.validate("Bearer valid", "/api/users/internal/profile", "POST");

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    }

    @Test
    void clientReadsOwnConsumption() {
        UUID id = UUID.randomUUID();
        loginAs(id, "CLIENT");

        ResponseEntity<Void> response = controller.validate(
                "Bearer valid", "/api/monitoring/consumption?userId=" + id + "&date=2026-11-10", "GET");

        assertEquals(HttpStatus.OK, response.getStatusCode());
    }

    @Test
    void clientCannotReadOtherConsumption() {
        loginAs(UUID.randomUUID(), "CLIENT");

        ResponseEntity<Void> response = controller.validate(
                "Bearer valid", "/api/monitoring/consumption?userId=" + UUID.randomUUID(), "GET");

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    }

    @Test
    void adminReadsMonitoring() {
        loginAs(UUID.randomUUID(), "ADMIN");

        ResponseEntity<Void> response = controller.validate(
                "Bearer valid", "/api/monitoring/consumption?userId=" + UUID.randomUUID(), "GET");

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
}
