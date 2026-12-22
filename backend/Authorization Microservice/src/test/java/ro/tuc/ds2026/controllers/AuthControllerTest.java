package ro.tuc.ds2026.controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;

import ro.tuc.ds2026.dtos.AuthResponse;
import ro.tuc.ds2026.dtos.LoginRequest;
import ro.tuc.ds2026.dtos.RegisterRequest;
import ro.tuc.ds2026.services.AuthService;

class AuthControllerTest {
    private final AuthService service = mock(AuthService.class);
    private final AuthController controller = new AuthController(service, 604800000L);
    private final AuthResponse issued =
            new AuthResponse("jwt", "Bearer", 900, UUID.randomUUID(), "admin", "ADMIN", "refresh-1");

    private LoginRequest login() {
        LoginRequest request = new LoginRequest();
        request.setUsername("admin");
        request.setPassword("secret-123");
        return request;
    }

    private String cookieOf(ResponseEntity<?> response) {
        return response.getHeaders().getFirst(HttpHeaders.SET_COOKIE);
    }

    @Test
    void loginSetsAnHttpOnlyRefreshCookieAndKeepsTheTokenOutOfTheBody() {
        when(service.login(any())).thenReturn(issued);

        ResponseEntity<AuthResponse> response = controller.login(login(), new MockHttpServletRequest());

        String cookie = cookieOf(response);
        assertTrue(cookie.startsWith("nexus_refresh=refresh-1"));
        assertTrue(cookie.contains("HttpOnly"));
        assertTrue(cookie.contains("SameSite=Strict"));
        assertTrue(cookie.contains("Path=/api/auth"));
        assertTrue(cookie.contains("Max-Age=604800"));
        assertFalse(cookie.contains("Secure"));
        assertNull(response.getBody().refreshToken());
        assertEquals("jwt", response.getBody().token());
    }

    @Test
    void theCookieIsSecureBehindAnHttpsProxy() {
        when(service.login(any())).thenReturn(issued);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Forwarded-Proto", "https");

        ResponseEntity<AuthResponse> response = controller.login(login(), request);

        assertTrue(cookieOf(response).contains("Secure"));
    }

    @Test
    void registrationAlsoSetsTheCookie() {
        when(service.register(any())).thenReturn(issued);

        ResponseEntity<AuthResponse> response =
                controller.register(new RegisterRequest(), new MockHttpServletRequest());

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertTrue(cookieOf(response).startsWith("nexus_refresh=refresh-1"));
    }

    @Test
    void refreshRotatesTheCookie() {
        AuthResponse rotated = new AuthResponse("jwt-2", "Bearer", 900, issued.userId(), "admin", "ADMIN", "refresh-2");
        when(service.refresh("refresh-1")).thenReturn(rotated);

        ResponseEntity<AuthResponse> response =
                controller.refresh("refresh-1", "nexus-web", new MockHttpServletRequest());

        assertTrue(cookieOf(response).startsWith("nexus_refresh=refresh-2"));
        assertEquals("jwt-2", response.getBody().token());
    }

    @Test
    void aRefreshWithoutANewRefreshTokenLeavesTheCookieAlone() {
        AuthResponse accessOnly = new AuthResponse("jwt-3", "Bearer", 900, issued.userId(), "admin", "ADMIN", null);
        when(service.refresh("refresh-1")).thenReturn(accessOnly);

        ResponseEntity<AuthResponse> response =
                controller.refresh("refresh-1", "nexus-web", new MockHttpServletRequest());

        assertNull(cookieOf(response));
        assertEquals("jwt-3", response.getBody().token());
    }

    @Test
    void refreshNeedsTheRequestMarker() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.refresh("refresh-1", null, new MockHttpServletRequest()));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
        verify(service, never()).refresh(any());
    }

    @Test
    void refreshNeedsTheCookie() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.refresh(null, "nexus-web", new MockHttpServletRequest()));

        assertEquals(HttpStatus.UNAUTHORIZED, error.getStatusCode());
    }

    @Test
    void logoutRevokesTheTokenAndClearsTheCookie() {
        ResponseEntity<Void> response = controller.logout("refresh-1", "nexus-web", new MockHttpServletRequest());

        assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
        assertTrue(cookieOf(response).contains("Max-Age=0"));
        verify(service).logout("refresh-1");
    }

    @Test
    void logoutWithoutACookieStillClearsIt() {
        ResponseEntity<Void> response = controller.logout(null, "nexus-web", new MockHttpServletRequest());

        assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
        verify(service, never()).logout(any());
    }
}
